<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner.png">
    <source media="(prefers-color-scheme: light)" srcset=".github/assets/banner-light.png">
    <img width="720" src=".github/assets/banner-light.png" alt="xManager - Freedom For Everyone">
  </picture>
</p>

<p align="center">
  <a href="https://xmanagerapp.com">Website</a> |
  <a href="https://xmanagerapp.com/features">Features</a> |
  <a href="https://xmanagerapp.com/faq">FAQ</a> |
  <a href="https://xmanagerapp.com/links">Links</a>
</p>

<p align="center">
  <a href="https://github.com/Team-xManager/xManager/releases/latest"><img src="https://img.shields.io/github/v/release/Team-xManager/xManager?label=latest&style=for-the-badge" alt="Latest release"></a>
  <a href="https://github.com/Team-xManager/xManager/releases/latest/download/xManager.apk"><img src="https://img.shields.io/badge/download-APK-brightgreen?style=for-the-badge" alt="Download APK"></a>
  <a href="https://ko-fi.com/xc3fff0e"><img src="https://img.shields.io/badge/ko--fi-support%20the%20project-ff5e5b?style=for-the-badge&logo=kofi&logoColor=white" alt="Ko-fi"></a>
</p>

---

## What this is

xManager is an Android app for finding, downloading and installing modified builds of Spotify. It keeps every build in one list, checks the file before it touches your phone, and installs it with the normal Android installer.

It started in 2020 as a small manager written in Sketchware. Version 6.0 is a full rewrite in Kotlin with Jetpack Compose, so the old Java source and the old Sketchware project are gone. Same app, same idea, new bones.

The app is free. There are no trackers, no analytics and no hidden code. Every download link it uses is public, and you can point it at a catalogue you host yourself if you want.

## What it does

| Area | What you get |
| --- | --- |
| Catalogue | Browse every build by app and version, see the size and the changelog before you download |
| Downloads | Pause and resume, or cancel and start over. Pick Wi-Fi only or allow mobile data |
| Safety | The APK signature is checked before install, so a file that has been swapped is refused |
| Install | Hand the file straight to Android, or open it later from the Downloads tab |
| Look | Four themes: System, Light, Dark and AMOLED |
| Language | 46 translations, plus English as the default |
| Updates | The app tells you when a new release is out and can install it for you |
| Tools | Open the app's settings, clear its cached data, uninstall it or launch it |
| Backup | Export your settings to a file and import them on another phone |
| Support | A supporters screen listing the people who donated on Ko-fi |

## Requirements

- Android 7.0 (API 24) or newer
- No root, no Xposed, no extra modules

## Download

Grab the latest APK from [the releases page](https://github.com/Team-xManager/xManager/releases/latest) or from [xmanagerapp.com](https://xmanagerapp.com).

The release APK is signed with the original xManager key, so it installs over an older version and keeps your settings.

## Build it yourself

You need JDK 17 and the Android SDK with platform 36.

```
git clone https://github.com/Team-xManager/xManager.git
cd xManager
./gradlew assembleRelease
```

On Windows use `gradlew.bat assembleRelease`.

The APK lands in `app/build/outputs/apk/release/`.

Release builds read their signing details from a file called `keystore.properties` in the project root. That file is not in the repo, so a fresh clone builds unsigned until you add your own:

```
storeFile=keystore/your-key.p12
storeType=PKCS12
keyAlias=your-alias
storePassword=your-password
keyPassword=your-password
```

GitHub Actions runs the same build on every push to `dev` and `main`. The workflow reads the key from repository secrets, and the finished APK is attached to the run as an artifact.

## Branches

| Branch | What happens here |
| --- | --- |
| `dev` | Work in progress. Send pull requests here |
| `main` | Stable code, the same build that goes out in a release |

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) first. Short version: send code changes and translations to the `dev` branch.

Translations live in `app/src/main/res/values-<code>/strings.xml`. Copy the English file, translate the values, keep the keys and the `%1$s` style placeholders exactly as they are.

## Credits

- xC3FFF0E, creator and maintainer
- Sherlock Holmes, co-founder of the original 2020 app
- Everyone who sent translations, fixes and ideas over the years
- Everyone on the supporters list

## Community

- Telegram: https://t.me/xManagerSupport
- Discord: https://discord.gg/dnpKn5Wufm
- Reddit: https://www.reddit.com/r/xManagerApp/
- Ko-fi: https://ko-fi.com/xc3fff0e

## Licence

GPL-3.0. See [LICENSE](LICENSE).

xManager does not host any audio, and it does not crack anything. It is a download manager for files that are already public. What you do with it is up to you.
