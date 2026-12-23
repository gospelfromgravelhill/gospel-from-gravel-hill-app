# The Gospel from Gravel Hill — iPhone app

The iPhone app is built on the `iphone` branch. Everything for iPhone is made and tested there, so `main` and the Android releases stay exactly as they are until the iPhone work is ready to join them.

Built and maintained by [From Gravel Hill Enterprises](https://fromgravelhill.ca/).

## How it works

The app uses Compose Multiplatform. Almost all of the app is in `shared/`, and both apps use it:

| Folder | What it holds |
|---|---|
| `shared/src/commonMain` | Every screen, the content list, settings, favourites, saved files, new content alerts and the play queue |
| `shared/src/iosMain` | The link between the shared code and the iPhone app |
| `shared/src/commonTest` | Tests that run on both Android and an iPhone simulator |
| `app/` | The Android app (unchanged features, now using the shared screens) |
| `iosApp/` | The iPhone app in Swift: audio, PDF pages, sharing, Mail, notices and background refresh |
| `iosApp/project.yml` | The Xcode project description. The build turns it into `iosApp.xcodeproj` with XcodeGen, so no Mac is needed |
| `iosApp/Configuration/Config.xcconfig` | The iPhone version number, app name and bundle ID |

Settings, favourites and saved files use the same storage as the Android app, so Android users keep everything when this code reaches `main`.

## What the build does

Every push to the `iphone` branch runs **Build iPhone app** (`.github/workflows/build-iphone.yml`):

1. **Android still builds:** runs the shared tests and builds an Android test APK. Nothing is signed for release and nothing is published.
2. **iPhone app (tests, pictures and private release):** runs the shared tests on an iPhone simulator, builds the app for the simulator, opens it on a simulated iPhone for 30 seconds and takes a picture of the first screen, then does the same on a 13-inch iPad. The build fails if the app closes unexpectedly. It then makes the release `.ipa` for real iPhones and iPads and keeps it in a private draft release.
3. **TestFlight:** only when the workflow is run by hand with the TestFlight box ticked. See below.

The Android release workflow (`build-app.yml`) only runs on `main`, so pushes to `iphone` never make an Android release.

Each run keeps:

- The draft release **iphone-v<version>** on the Releases page: `FGHGospel-<version>-unsigned.ipa`, the release build for real devices. Drafts can only be seen by people with write access to the repository.
- `iphone-simulator-<version>-build-<number>`: the simulator app, `iphone-first-screen.png` and `ipad-first-screen.png` (in sizes the App Store accepts) and the Xcode build logs.
- `android-test-build`: the Android test APK.

## Version numbers

The iPhone version is `MARKETING_VERSION` in `iosApp/Configuration/Config.xcconfig`, starting at `0.0.1`. Raise the last number by 1 for each new iPhone version and add a `## iPhone 0.0.N` section to `CHANGELOG.md`. The build number is the workflow run number, so it always goes up, which the App Store requires.

The Android version stays in `app/build.gradle.kts`.

## Trying the app without a Mac

- Open the run on the **Actions** tab and download the `iphone-simulator-…` file. `iphone-first-screen.png` shows the app running on a simulated iPhone.
- The simulator zip runs in Xcode's simulator on any Mac. Browser-based iPhone simulators that accept a simulator `.zip` can also run it. The zip contains both Apple silicon and Intel builds.
- A simulator build can't be installed on a real iPhone. Use the unsigned `.ipa` below instead.

## Trying the app on your own iPhone or iPad (free, from Windows)

Download the `.ipa` from the draft release **iphone-v<version>**. It is unsigned; a free Apple ID can sign it for your own devices:

1. On the Windows PC, install Apple's iTunes and iCloud from apple.com (not the Microsoft Store versions), then **Sideloadly** (sideloadly.io).
2. Connect the iPhone or iPad with a USB cable and tap **Trust** on it.
3. Open Sideloadly, drag in `FGHGospel-<version>-unsigned.ipa`, enter your Apple ID and click **Start**.
4. On the iPhone, open **Settings → General → VPN & Device Management**, tap your Apple ID and tap **Trust**. On iOS 16 and later, also turn on **Settings → Privacy & Security → Developer Mode** and restart when asked.

Limits of a free Apple ID: the app stops opening after 7 days until it is signed and installed again (your saved items are kept), and only 3 apps installed this way can be on a device at once. Only devices you connect yourself can have it; sharing with other people needs the membership below.

## iPhone and Android differences

These work differently on iPhone, or don't match Android yet:

- **Saving for offline:** files are saved while the app is open. If the app is closed partway through, saving starts again the next time it is opened (Android keeps going in the background).
- **New content alerts:** iOS decides when background checks run, so they may be less regular than Android's twice a day. The app also checks every time it opens.
- **Wallpaper colours:** Android only, so the setting doesn't show on iPhone.
- **Get the latest version:** Android only (it points to the APK). On iPhone, Share this app sends the website link.
- **Opening a PDF in another app** uses the iPhone's "Open in" menu (Books, Files and so on).
- **Back:** use the back arrow at the top of each screen.

## Real iPhones and the App Store (later)

Installing on real iPhones, TestFlight and the App Store all need a paid **Apple Developer Program** membership (US$99 a year), in the name that should show as the seller. Then:

1. In App Store Connect, add the app with the bundle ID `ca.fromgravelhill.gospel` (Certificates, Identifiers & Profiles → Identifiers).
2. Make an **Apple Distribution** certificate and export it as a `.p12` file with a password.
3. Make an **App Store** provisioning profile for `ca.fromgravelhill.gospel` that uses that certificate.
4. Make an **App Store Connect API key** (Users and Access → Integrations → App Store Connect API) with the App Manager role. Download the `.p8` file once and note the Key ID and Issuer ID.
5. Add these repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `IOS_CERTIFICATE_P12_BASE64` | The `.p12` file as base64 text |
| `IOS_CERTIFICATE_PASSWORD` | The `.p12` password |
| `IOS_PROVISIONING_PROFILE_BASE64` | The `.mobileprovision` file as base64 text |
| `APPLE_TEAM_ID` | Your 10-character team ID |
| `APP_STORE_CONNECT_KEY_ID` | The API key's Key ID |
| `APP_STORE_CONNECT_ISSUER_ID` | The Issuer ID |
| `APP_STORE_CONNECT_KEY_BASE64` | The `.p8` file as base64 text |

On Windows, this PowerShell line copies a file as base64 text, ready to paste into a secret:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\path\to\file")) | Set-Clipboard
```

6. Run **Actions → Build iPhone app → Run workflow**, choose the `iphone` branch and tick the TestFlight box. The build appears in TestFlight once Apple has processed it.

The signed `.ipa` is also added to the private draft release as `FGHGospel-<version>-appstore.ipa`.

### What Apple requires, and where it is

| Requirement | Where it is |
|---|---|
| Built with Xcode 26 or later | The build picks Xcode 26 by itself |
| Privacy manifest | `iosApp/iosApp/PrivacyInfo.xcprivacy` (no tracking, nothing collected) |
| Scene start-up, needed once builds move to Xcode 27 | `iosApp/iosApp/SceneDelegate.swift` |
| Privacy policy address | https://gospel.fromgravelhill.ca/app-privacy/ (also linked in the app under More, Privacy) |
| Support address | https://gospel.fromgravelhill.ca/contact/ |
| Encryption question | Answered in `Info.plist`: only standard encryption |
| 1024 px icon with no see-through areas | `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset` |
| Screenshots, 6.9-inch iPhone and 13-inch iPad | Saved by each build |

Apple reviews apps before they go on the App Store. Apps that mostly show website content get a closer look, so the listing should point out what the app adds: reading offline, background audio with lock screen controls, saving, favourites and alerts.

## Keeping the iphone branch up to date

When `main` gets new Android changes, merge `main` into `iphone`. Files that moved into `shared/` (the screens and data code) will show as conflicts and need the same change made in their new place under `shared/src/commonMain`.
