// The Gospel from Gravel Hill - what the shared code asks of the iPhone:
// Safari, the share sheet, Mail, notices, background refresh, PDF pages and the player.
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/

import BackgroundTasks
import PDFKit
import SafariServices
import Shared
import UIKit
import UserNotifications

final class AppBridge: NSObject, IosBridge {

    static let refreshTaskId = "ca.fromgravelhill.gospel.refresh"
    private static let checksKey = "gospel.backgroundChecks"

    weak var host: HostViewController?

    private let pdfLock = NSLock()
    private var pdfs: [Int32: PDFDocument] = [:]
    private var nextPdf: Int32 = 1
    private lazy var engine = NativeAudioEngine()
    private var documentController: UIDocumentInteractionController?
    private var notifyAllowed = false

    override init() {
        super.init()
        refreshNotificationStatus()
    }

    // MARK: Folders and version

    func appVersion() -> String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.0.0"
    }

    func filesDirectory() -> String {
        let url = folder(.applicationSupportDirectory)
        // Saved PDFs and recordings can be large and can be downloaded again, so keep them out of iCloud backups.
        var offline = url.appendingPathComponent("offline", isDirectory: true)
        try? FileManager.default.createDirectory(at: offline, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? offline.setResourceValues(values)
        return url.path
    }

    func cacheDirectory() -> String {
        folder(.cachesDirectory).path
    }

    private func folder(_ kind: FileManager.SearchPathDirectory) -> URL {
        let base = FileManager.default.urls(for: kind, in: .userDomainMask)[0]
        let url = base.appendingPathComponent("Gospel", isDirectory: true)
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }

    // MARK: Web, sharing and mail

    func openWeb(url: String) {
        guard let link = URL(string: url) else { return }
        onMain {
            if let scheme = link.scheme?.lowercased(), scheme == "http" || scheme == "https", let host = self.host {
                let safari = SFSafariViewController(url: link)
                host.topMost.present(safari, animated: true)
            } else {
                UIApplication.shared.open(link)
            }
        }
    }

    func shareText(title: String, text: String) {
        present(items: [text])
    }

    func shareFile(path: String, title: String, text: String) {
        present(items: [URL(fileURLWithPath: path), text])
    }

    private func present(items: [Any]) {
        onMain {
            guard let host = self.host else { return }
            let sheet = UIActivityViewController(activityItems: items, applicationActivities: nil)
            if let popover = sheet.popoverPresentationController {
                // iPad shows the share sheet as a bubble; point it at the middle of the screen.
                popover.sourceView = host.view
                popover.sourceRect = CGRect(x: host.view.bounds.midX, y: host.view.bounds.midY, width: 1, height: 1)
                popover.permittedArrowDirections = []
            }
            host.topMost.present(sheet, animated: true)
        }
    }

    func openInOtherApp(path: String) -> Bool {
        guard let host = host else { return false }
        let controller = UIDocumentInteractionController(url: URL(fileURLWithPath: path))
        if path.lowercased().hasSuffix(".pdf") { controller.uti = "com.adobe.pdf" }
        documentController = controller
        let view: UIView = host.topMost.view
        let rect = CGRect(x: view.bounds.midX, y: view.bounds.maxY - 80, width: 1, height: 1)
        return controller.presentOptionsMenu(from: rect, in: view, animated: true)
    }

    func openMail(to: String, subject: String) -> Bool {
        var parts = URLComponents()
        parts.scheme = "mailto"
        parts.path = to
        parts.queryItems = [URLQueryItem(name: "subject", value: subject)]
        guard let url = parts.url, UIApplication.shared.canOpenURL(url) else { return false }
        UIApplication.shared.open(url)
        return true
    }

    // MARK: Notices

    func refreshNotificationStatus() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            let status = settings.authorizationStatus
            self.notifyAllowed = status == .authorized || status == .provisional || status == .ephemeral
        }
    }

    func canNotify() -> Bool {
        notifyAllowed
    }

    func requestNotifications(callback: IosBoolCallback) {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            self.notifyAllowed = granted
            callback.done(value: granted)
        }
    }

    func postNotification(title: String, text: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = text
        content.sound = .default
        let request = UNNotificationRequest(identifier: "new-content", content: content, trigger: nil)
        UNUserNotificationCenter.current().add(request)
    }

    // MARK: Background refresh

    func setBackgroundChecks(on: Bool) {
        UserDefaults.standard.set(on, forKey: AppBridge.checksKey)
        if on {
            scheduleBackgroundCheckIfOn()
        } else {
            BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: AppBridge.refreshTaskId)
        }
    }

    /// iOS decides when the check really runs; this asks for one in about six hours.
    func scheduleBackgroundCheckIfOn() {
        guard UserDefaults.standard.bool(forKey: AppBridge.checksKey) else { return }
        let request = BGAppRefreshTaskRequest(identifier: AppBridge.refreshTaskId)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 6 * 60 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    // MARK: Status bar

    func setStatusBarLightIcons(light: Bool) {
        onMain { self.host?.lightIcons = light }
    }

    // MARK: PDF pages

    func pdfOpen(path: String) -> Int32 {
        guard let document = PDFDocument(url: URL(fileURLWithPath: path)) ?? pictureDocument(path), !document.isLocked else { return -1 }
        pdfLock.lock()
        defer { pdfLock.unlock() }
        let handle = nextPdf
        nextPdf += 1
        pdfs[handle] = document
        return handle
    }

    /// A chart can be a picture. It is shown as a PDF with one page.
    private func pictureDocument(_ path: String) -> PDFDocument? {
        guard let picture = UIImage(contentsOfFile: path), let page = PDFPage(image: picture) else { return nil }
        let document = PDFDocument()
        document.insert(page, at: 0)
        return document
    }

    private func document(_ handle: Int32) -> PDFDocument? {
        pdfLock.lock()
        defer { pdfLock.unlock() }
        return pdfs[handle]
    }

    func pdfPageCount(handle: Int32) -> Int32 {
        Int32(document(handle)?.pageCount ?? 0)
    }

    func pdfPageAspect(handle: Int32, index: Int32) -> Float {
        guard let page = document(handle)?.page(at: Int(index)) else { return 0.7 }
        let box = page.bounds(for: .cropBox)
        guard box.width > 0, box.height > 0 else { return 0.7 }
        let turned = abs(page.rotation) % 180 == 90
        return Float(turned ? box.height / box.width : box.width / box.height)
    }

    func pdfRenderPage(handle: Int32, index: Int32, width: Int32, height: Int32) -> Data? {
        guard let page = document(handle)?.page(at: Int(index)), width > 0, height > 0 else { return nil }
        let size = CGSize(width: CGFloat(width), height: CGFloat(height))
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        let image = UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor.white.setFill()
            context.fill(CGRect(origin: .zero, size: size))
            // PDFKit draws the page the right way up, turned as the PDF says, fitted to the size.
            let picture = page.thumbnail(of: size, for: .cropBox)
            picture.draw(in: CGRect(origin: .zero, size: size))
        }
        return image.pngData()
    }

    func pdfClose(handle: Int32) {
        pdfLock.lock()
        defer { pdfLock.unlock() }
        pdfs.removeValue(forKey: handle)
    }

    // MARK: Audio

    func audioEngine() -> AudioEngine {
        engine
    }

    private func onMain(_ work: @escaping () -> Void) {
        if Thread.isMainThread {
            work()
        } else {
            DispatchQueue.main.async(execute: work)
        }
    }
}
