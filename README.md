# The Gospel from Gravel Hill — Android and iPhone app

> “…the glorious gospel of the blessed God…” — 1 Timothy 1:11

The app version of [The Gospel from Gravel Hill](https://gospel.fromgravelhill.ca/): gospel tracts, articles, books and gospel and ministry messages, made for reading and listening on a phone.

## What it does

- **Library** — every tract (in all its languages), article and book from the website, with covers, search, and filters by language, format, author and series.
- **Reader** — tracts, articles and books open inside the app, page by page, with pinch and double-tap zoom. The app remembers your page.
- **Audio** — messages listed by speaker and by conference year. Plays in the background with lock screen and headphone controls, a sleep timer and playback speed. The app remembers where you stopped in each message.
- **Send a tract** — share the PDF itself with WhatsApp, Messages or email, so it can be read without visiting a website.
- **New content alerts** — an optional notice when new tracts, articles, books or messages are added.
- **Works offline** — the full list of content is built into the app. Tap *Save for offline* on any tract, article, book or message series to keep it on your phone.
- **Favourites** — tap the heart on anything to find it quickly under *Saved*.
- **Always up to date** — new tracts, articles and messages added to the website appear in the app by themselves.
- **Light and dark mode** — follows your phone, or choose one in Settings.
- **Private** — no sign-in, no advertising and no analytics.

## Download

Get the latest Android APK from the [Releases](../../releases/latest) page.

The iPhone version is being built on the `iphone` branch. See [IPHONE.md](IPHONE.md).

## How the code is laid out

- `shared/` — the screens, content list, settings, saved files, alerts and play queue, used by both apps (Kotlin and Compose Multiplatform).
- `app/` — the Android app: background player (Media3), downloads and alerts (WorkManager), PDF pages and sharing.
- `iosApp/` — the iPhone app: background player (AVPlayer), PDF pages (PDFKit), sharing, alerts and background refresh, in Swift.

## Credits

Content: [The Gospel from Gravel Hill](https://gospel.fromgravelhill.ca/), carrying on the work of *The Glorious Gospel* begun by Scott G. MacLeod. Website content is shared under the website's own licence (CC BY-NC-SA 4.0).

Built and maintained by **[From Gravel Hill Enterprises](https://fromgravelhill.ca/)**.

App code: MIT License (see [LICENSE](LICENSE)). Fonts: Literata and Barlow Semi Condensed, SIL Open Font License 1.1 (see [FONTS-LICENSE.txt](FONTS-LICENSE.txt)).
