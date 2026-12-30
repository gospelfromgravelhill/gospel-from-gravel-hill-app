# Google Play files

Everything used for the app's Google Play page, kept here so it can be reused or replaced. Changing anything in this folder doesn't start a new build of the app.

Built and maintained by [From Gravel Hill Enterprises](https://fromgravelhill.ca/).

| File or folder | What it is | Size |
|---|---|---|
| `graphics/icon-512.png` | App icon for the store page | 512 x 512 |
| `graphics/feature-graphic-1024x500.png` | Banner at the top of the store page | 1024 x 500 |
| `graphics/phone/` | Phone screenshots | 1080 x 1920 |
| `graphics/tablet-7/` | 7-inch tablet screenshots | 1080 x 1920 |
| `graphics/tablet-10/` | 10-inch tablet screenshots | 1440 x 2560 |
| `background-audio.mp4` | The video Google asks for: a message started by hand that plays on after leaving the app. It goes on YouTube as Unlisted | 1080 x 1920 |
| `en-CA/` | Title, descriptions and release notes | |
| `take_pictures.py` | Takes the screenshots and the video | |

## Screenshots

The current ones are from version 0.0.6. They are numbered in the order they appear on the store page:

1. Home
2. Library
3. A topic
4. A tract
5. The reader
6. Audio
7. The player
8. Dark mode

To take a new set:

1. In GitHub, open **Actions > Google Play pictures > Run workflow**. It takes about 15 minutes.
2. Download **google-play-pictures** from the bottom of the finished run, and look through the pictures.
3. Copy its `phone`, `tablet-7` and `tablet-10` folders into `graphics/`, and the video beside this file.
4. Commit them, then upload them in Play Console under **Grow users > Store presence > Main store listing**.
