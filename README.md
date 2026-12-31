# flip-launcher

A home screen for Android flip phones, built for the D-pad and the keypad instead of a touch screen.
It looks like a 90s desktop, stays small (the release APK is under 1 MB) and has no internet permission,
so nothing you do with it can leave the phone.

Made for and tested on a Kyocera DIGNO Keitai 4 (Android 10, 480x854, 1 GB RAM). Nothing in the code depends
on that model; it runs on Android 8.1 and newer.

## Motivation

While I ended up really liking the stock launcher my Kyocera A203KC came with, surprisingly might I add, I
decided to make my own due to its lack of customisability and some important features I needed to make my
day-to-day easier and more enjoyable.

What you get is a **keypad-first launcher** that enables complete customisation of the buttons and tries to
deliver any action you desire in as few clicks as possible while looking, in my opinion, quite nice.

I would greatly appreciate any feedback! Especially, please please please, any **bug or feature requests as a
GitHub issue** in the official repo!

I will not get in your way any more now, so I hope you simply do not notice me anymore!

## Screenshots

| Home | App list | Favorites |
| --- | --- | --- |
| <img src="docs/screenshots/home.png" width="200" alt="Home with the clock and the date"> | <img src="docs/screenshots/app-list.png" width="200" alt="App list with Retro icons and the alphabet on the right"> | <img src="docs/screenshots/favorites.png" width="200" alt="Twelve favorites in a grid"> |

| Quick settings | Settings | Options for an app |
| --- | --- | --- |
| <img src="docs/screenshots/quick-settings.png" width="200" alt="Six controls with a message below them"> | <img src="docs/screenshots/settings.png" width="200" alt="Launcher Settings with its six sections"> | <img src="docs/screenshots/app-options.png" width="200" alt="Window with Change icon and App info"> |

## What the keys do on home

| Key | Opens |
| --- | --- |
| Up | Settings |
| Left | Quick settings and notifications |
| Right | App list |
| Down | Contacts |
| Center | Favorites |
| Pick-up key | Call favorites |
| 0-9, *, # | The dialer, with that digit |

Every key can be given another tap and hold action in Settings > Keys. On all other pages the two modifier keys
do what the bar at the bottom says.

## Build and install

You need Android Studio, or the Android SDK and JDK 21.

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Debug builds are a separate app (`com.pfragman.fliplauncher.debug`, "flip-launcher debug") that installs next to
the real one.

## Check a change

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug
```

Device tests need an emulator with a 480x854 screen and Android 10. With a phone plugged in as well, name the
emulator, so that the tests stay off the phone:

```bash
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest
```

GitHub runs the unit tests, lint and a release build on every push to `main` and on pull requests.

## Make a release

Pushing a tag such as `v1.1.0` makes GitHub check the version, run the unit tests and lint, build the signed APK and
publish it as a release. Nothing is published if one of these fails.

1. In `app/build.gradle.kts`, set `versionName` to the new version and raise `versionCode` by one. Commit and push
   to `main`.
2. Run the device tests, because GitHub does not.
3. Tag that commit and push the tag:

```bash
git tag v1.1.0
git push origin v1.1.0
```

### The release key

A phone takes updates only from the key that signed the installed app, so keep the key file and its password in a
password manager and a second place. Neither belongs in this repository. This is needed once:

```bash
keytool -genkeypair -keystore ~/flip-launcher-release.jks -storetype PKCS12 -alias release -keyalg RSA -keysize 4096 -validity 10000
base64 -i ~/flip-launcher-release.jks | gh secret set RELEASE_KEYSTORE_BASE64
gh secret set RELEASE_KEYSTORE_PASSWORD
```

To sign your own release builds with it too, add this to `~/.gradle/gradle.properties`. Without it they are signed
with the debug key, and cannot be installed over a published release.

```properties
flipLauncherKeystore=/full/path/to/flip-launcher-release.jks
flipLauncherKeystorePassword=...
```

## Where things are

Everything is in `app/src/main/java/com/pfragman/fliplauncher/`:

| Folder | What it holds |
| --- | --- |
| `MainActivity.kt` | Shows one page at a time and sends each key to the right place |
| `ui/` | The pages, popups and their parts; `ui/settings/` has one class per Settings section |
| `keys/`, `navigation/` | What each key does, and how pages lead to each other |
| `notifications/`, `service/` | Reading notifications and calls from other apps |
| `wallpaper/`, `clock/`, `icons/`, `timer/`, `keepalive/`, `setup/`, `calls/` | One feature each |
| `data/` | Saved settings, favorites and the app list |
| `theme/` | The look; its pictures and colors are in `app/src/main/themes/retro/` |

`framework-stubs/` holds the shape of one Android class that the SDK leaves out (for the hotspot switch).
`tools/` has the Python scripts that draw the Retro icons and the Pixel clock font.

[PLAN.md](PLAN.md) lists what is done and what is next. Third-party icons are credited in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## License

Copyright (C) 2026 pfragman

flip-launcher is free software under the [GNU General Public License, version 3](LICENSE). You may use, change and
share it, and a changed version that you share must stay under the same license with its source. It comes with no
warranty. The SerenityOS icons keep their own license, see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
