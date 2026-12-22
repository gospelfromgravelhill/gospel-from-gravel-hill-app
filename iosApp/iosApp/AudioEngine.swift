// The Gospel from Gravel Hill - plays messages with Apple's AVPlayer, in the background,
// with the lock screen, Control Center, headphone and CarPlay-style controls.
// The play queue, resume points and sleep timer are in the shared code (QueuePlayer.kt).
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/

import AVFoundation
import MediaPlayer
import Shared
import UIKit

final class NativeAudioEngine: NSObject, AudioEngine {

    private let player = AVPlayer()
    private var listener: AudioEngineListener?
    private var speed: Float = 1
    private var title = ""
    private var album = ""
    private var failed = false
    private var ready = false
    private var pendingStartMs: Int64 = 0
    private var pendingPlay = false
    private var endObserver: NSObjectProtocol?
    private var statusObservation: NSKeyValueObservation?
    private var timeObserver: Any?
    private var wasPlayingBeforeInterruption = false
    private let nextCommand = MPRemoteCommandCenter.shared().nextTrackCommand
    private let previousCommand = MPRemoteCommandCenter.shared().previousTrackCommand

    override init() {
        super.init()
        player.automaticallyWaitsToMinimizeStalling = true
        setUpRemoteCommands()
        NotificationCenter.default.addObserver(
            self,
            selector: #selector(interrupted(_:)),
            name: AVAudioSession.interruptionNotification,
            object: AVAudioSession.sharedInstance()
        )
        timeObserver = player.addPeriodicTimeObserver(
            forInterval: CMTime(seconds: 1, preferredTimescale: 600),
            queue: .main
        ) { [weak self] _ in
            self?.updateNowPlaying()
        }
    }

    // MARK: AudioEngine (called by the shared code on the main thread)

    func setListener(listener: AudioEngineListener?) {
        self.listener = listener
    }

    func load(url: String, title: String, album: String, startMs: Int64, autoPlay: Bool) {
        activateSession()
        self.title = title
        self.album = album
        failed = false
        ready = false
        pendingStartMs = max(0, startMs)
        pendingPlay = autoPlay

        let address: URL? = url.hasPrefix("/") ? URL(fileURLWithPath: url) : URL(string: url)
        guard let link = address else {
            failed = true
            return
        }
        let item = AVPlayerItem(url: link)
        // Keeps voices natural at faster or slower speeds.
        item.audioTimePitchAlgorithm = .timeDomain

        if let old = endObserver { NotificationCenter.default.removeObserver(old) }
        endObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] _ in
            self?.pendingPlay = false
            self?.updateNowPlaying()
            self?.listener?.onEnded()
        }

        statusObservation = item.observe(\.status, options: [.new]) { [weak self] item, _ in
            DispatchQueue.main.async { self?.statusChanged(item) }
        }

        player.pause()
        player.replaceCurrentItem(with: item)
        updateNowPlaying()
    }

    private func statusChanged(_ item: AVPlayerItem) {
        guard item === player.currentItem else { return }
        switch item.status {
        case .readyToPlay:
            if ready { return }
            ready = true
            let start = pendingStartMs
            let finish: (Bool) -> Void = { [weak self] _ in
                guard let self = self else { return }
                if self.pendingPlay {
                    self.player.playImmediately(atRate: self.speed)
                }
                self.updateNowPlaying()
            }
            if start > 0 {
                player.seek(to: CMTime(value: start, timescale: 1000), toleranceBefore: .zero, toleranceAfter: .zero, completionHandler: finish)
            } else {
                finish(true)
            }
        case .failed:
            failed = true
            pendingPlay = false
            updateNowPlaying()
        default:
            break
        }
    }

    func resume() {
        activateSession()
        pendingPlay = true
        if ready {
            player.playImmediately(atRate: speed)
        }
        updateNowPlaying()
    }

    func pause() {
        pendingPlay = false
        player.pause()
        updateNowPlaying()
    }

    func seekTo(ms: Int64) {
        if !ready {
            pendingStartMs = max(0, ms)
            return
        }
        player.seek(to: CMTime(value: max(0, ms), timescale: 1000), toleranceBefore: .zero, toleranceAfter: .zero) { [weak self] _ in
            self?.updateNowPlaying()
        }
    }

    func setSpeed(speed: Float) {
        self.speed = speed
        if #available(iOS 16.0, *) {
            player.defaultRate = speed
        }
        if player.rate != 0 {
            player.rate = speed
        }
        updateNowPlaying()
    }

    func clear() {
        pendingPlay = false
        player.pause()
        player.replaceCurrentItem(with: nil)
        statusObservation = nil
        if let old = endObserver {
            NotificationCenter.default.removeObserver(old)
            endObserver = nil
        }
        ready = false
        failed = false
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    func positionMs() -> Int64 {
        if !ready { return pendingStartMs }
        let seconds = CMTimeGetSeconds(player.currentTime())
        return seconds.isFinite ? Int64(seconds * 1000) : 0
    }

    func durationMs() -> Int64 {
        guard let item = player.currentItem else { return 0 }
        let seconds = CMTimeGetSeconds(item.duration)
        return seconds.isFinite && seconds > 0 ? Int64(seconds * 1000) : 0
    }

    func isPlaying() -> Bool {
        player.rate != 0 || (pendingPlay && !ready && !failed)
    }

    func isBuffering() -> Bool {
        if failed { return false }
        if pendingPlay && !ready { return true }
        return player.timeControlStatus == .waitingToPlayAtSpecifiedRate
    }

    func hasFailed() -> Bool {
        failed || player.currentItem?.status == .failed
    }

    func setQueueInfo(hasPrevious: Bool, hasNext: Bool) {
        nextCommand.isEnabled = hasNext
        previousCommand.isEnabled = true
    }

    // MARK: Lock screen and headphones

    private func activateSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .spokenAudio, policy: .longFormAudio)
        try? session.setActive(true)
    }

    private func setUpRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.addTarget { [weak self] _ in
            self?.resume()
            return .success
        }
        center.pauseCommand.addTarget { [weak self] _ in
            self?.pause()
            return .success
        }
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            guard let self = self else { return .commandFailed }
            if self.isPlaying() { self.pause() } else { self.resume() }
            return .success
        }
        center.skipBackwardCommand.preferredIntervals = [10]
        center.skipBackwardCommand.addTarget { [weak self] _ in
            guard let self = self else { return .commandFailed }
            self.seekTo(ms: max(0, self.positionMs() - 10_000))
            return .success
        }
        center.skipForwardCommand.preferredIntervals = [30]
        center.skipForwardCommand.addTarget { [weak self] _ in
            guard let self = self else { return .commandFailed }
            self.seekTo(ms: self.positionMs() + 30_000)
            return .success
        }
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let self = self, let change = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            self.seekTo(ms: Int64(change.positionTime * 1000))
            return .success
        }
        nextCommand.addTarget { [weak self] _ in
            self?.listener?.onRemoteNext()
            return .success
        }
        previousCommand.addTarget { [weak self] _ in
            self?.listener?.onRemotePrevious()
            return .success
        }
        nextCommand.isEnabled = false
    }

    private func updateNowPlaying() {
        guard player.currentItem != nil else { return }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: title,
            MPMediaItemPropertyArtist: album,
            MPMediaItemPropertyAlbumTitle: album,
            MPNowPlayingInfoPropertyElapsedPlaybackTime: Double(positionMs()) / 1000,
            MPNowPlayingInfoPropertyPlaybackRate: Double(player.rate),
            MPNowPlayingInfoPropertyDefaultPlaybackRate: Double(speed),
        ]
        let duration = durationMs()
        if duration > 0 {
            info[MPMediaItemPropertyPlaybackDuration] = Double(duration) / 1000
        }
        if let image = UIImage(named: "NowPlaying") {
            info[MPMediaItemPropertyArtwork] = MPMediaItemArtwork(boundsSize: image.size) { _ in image }
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }

    // A phone call or another app's sound paused playback; carry on afterwards when iOS says so.
    @objc private func interrupted(_ note: Notification) {
        guard let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: raw) else { return }
        DispatchQueue.main.async {
            switch type {
            case .began:
                self.wasPlayingBeforeInterruption = self.pendingPlay
                self.pendingPlay = false
                self.updateNowPlaying()
            case .ended:
                let rawOptions = note.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt ?? 0
                let options = AVAudioSession.InterruptionOptions(rawValue: rawOptions)
                if options.contains(.shouldResume) && self.wasPlayingBeforeInterruption {
                    self.resume()
                }
                self.wasPlayingBeforeInterruption = false
            @unknown default:
                break
            }
        }
    }
}
