<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner.png">
    <source media="(prefers-color-scheme: light)" srcset=".github/assets/banner-light.png">
    <img width="720" src=".github/assets/banner-light.png" alt="xManager - Freedom For Everyone">
  </picture>
</p>

<p align="center">
<a href="https://github.com/Team-xManager/xManager/actions/workflows/android-build.yml"><img src="https://github.com/Team-xManager/xManager/actions/workflows/android-build.yml/badge.svg?branch=main" alt="Android Build" height="20"></a>&nbsp;<a href="https://github.com/Team-xManager/xManager/releases/latest"><img src="https://img.shields.io/github/v/release/Team-xManager/xManager?label=latest&color=238636&logo=github&logoColor=white" alt="Latest release" height="20"></a>&nbsp;<a href="https://xmanagerapp.com"><img src="https://img.shields.io/badge/Website-xmanagerapp.com-555555?logo=googlechrome&logoColor=white" alt="xManager website" height="20"></a>&nbsp;<a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-555555" alt="License" height="20"></a>&nbsp;<a href="https://ko-fi.com/xc3fff0e"><img src="https://img.shields.io/badge/Support-Ko--fi-ff5f5f?logo=kofi&logoColor=white" alt="Support on Ko-fi" height="20"></a>
</p>

<p align="center">
  <a href="https://github.com/Team-xManager/xManager/releases/latest">Latest release</a>
  &nbsp;&middot;&nbsp;
  <a href="https://xmanagerapp.com">Website</a>
  &nbsp;&middot;&nbsp;
  <a href="https://xmanagerapp.com/faq">FAQ</a>
  &nbsp;&middot;&nbsp;
  <a href="https://ko-fi.com/xc3fff0e">Support</a>
  &nbsp;&middot;&nbsp;
  <a href="RELEASES.md">Release checklist</a>
  &nbsp;&middot;&nbsp;
  <a href="CHANGELOG.md">Changelog</a>
  &nbsp;&middot;&nbsp;
  <a href="CONTRIBUTING.md">Contributing</a>
  &nbsp;&middot;&nbsp;
  <a href="SECURITY.md">Security</a>
</p>

<p align="center">
  <a href="https://trendshift.io/repositories/1841" target="_blank"><img src="https://trendshift.io/api/badge/repositories/1841" width="250" height="55" alt="Trendshift - #1 Repository Of The Day"></a>
</p>

xManager is an Android app for finding, downloading and installing modified builds of Spotify. Every build sits in one list, the file is checked before it reaches your phone, and Android's own installer takes it from there.

It started in 2020 as a small manager written in Sketchware. Version 6.0 is a full rewrite in Kotlin and Jetpack Compose, so the old Java source is gone. Same app, same idea, new bones.

The app is free. No trackers, no analytics, no hidden code. Every link it uses is public, and you can point it at a catalogue you host yourself.

**Scope.** This repository and its tracker are for the xManager app only. We do not build or patch Spotify, and we cannot fix what a modified build does once it is installed. Issues and pull requests about Spotify itself are closed without a reply. For chat and general help, use Telegram or Reddit.

<br>

<h2 align="center">Features</h2>

<table>
  <tr>
    <td width="25%" valign="top" align="center">
      <strong>Catalogue</strong><br>
      Every build in one list, with the version, the file size and the notes shown before you download anything. Sort it the way you work.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Downloads</strong><br>
      Pause a download whenever you like, or stop it and throw the partial file away. Resuming asks the server only for the bytes still missing.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Signature check</strong><br>
      Before anything installs, the new file is compared with the copy on your phone. If the certificates differ, the install stops and tells you why.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Built-in installer</strong><br>
      The file goes straight to Android's installer. No file manager, no share sheet. You can also open or uninstall a build from the same row.
    </td>
  </tr>
  <tr>
    <td width="25%" valign="top" align="center">
      <strong>Themes</strong><br>
      Pick System, Light, Dark or true-black AMOLED, then choose an accent colour or let it follow your wallpaper.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Translations</strong><br>
      46 languages cover every screen and every splash line, with right-to-left layouts for the languages that need them.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Updates</strong><br>
      The app tells you when a new release is out and installs it for you. The download lands in your Downloads tab, not in a browser.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Backup</strong><br>
      Export your settings and your custom catalogue addresses to a file, then restore them on another phone.
    </td>
  </tr>
</table>

<br>

<h2 align="center">How to use</h2>

<ol>
  <li><strong>Install xManager.</strong> Grab the APK from the releases page or from xmanagerapp.com. Android 7.0 or newer is required.</li>
  <li><strong>Open the Home tab.</strong> Your builds are listed there with their version and size. Tap one to see what changed in it.</li>
  <li><strong>Download the build.</strong> It lands in the Downloads tab, where you can pause it, cancel it or install it when it finishes.</li>
  <li><strong>Install it.</strong> Android asks you to allow installs from xManager the first time. After that it is one tap.</li>
  <li><strong>Come back for updates.</strong> When a new release is out, a card appears in the app and takes you straight to it.</li>
  <li><strong>Tune it in Settings.</strong> Themes, language, download rules, custom catalogue addresses and your backup all live there.</li>
</ol>

<h2 align="center">Advanced and power users</h2>

<p align="center">
  If you like shaping your own setup, there is room for that. Nothing here is on by default and nothing is hidden.
</p>

<table>
  <tr>
    <td width="25%" valign="top" align="center">
      <strong>Your own catalogue</strong><br>
      Add extra catalogue addresses in Settings. They are tried before the built-in one, so you can host your own list and keep it first.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Wi-Fi only</strong><br>
      Hold downloads back until you are on Wi-Fi, so a large build never eats into your data plan.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>Ad switches</strong><br>
      Each ad format has its own switch. Turn off the ones you do not want and leave the rest alone.
    </td>
    <td width="25%" valign="top" align="center">
      <strong>App tools</strong><br>
      Open a build's app settings, clear its cached data, uninstall it or launch it, without leaving xManager.
    </td>
  </tr>
</table>

<p align="center">
  There is no root, no Xposed and no extra module to install. If a build needs one of those, xManager will tell you instead of failing quietly.
</p>

<br>

<h2 align="center">Release downloads</h2>

<p align="center">
  One APK covers every supported device. There are no separate builds per processor type.
</p>

<table>
  <tr>
    <td width="50%" valign="top" align="center">
      <strong>From GitHub</strong><br>
      The release page carries the signed APK as <code>xManager.apk</code>. That is the same file the website links to.
    </td>
    <td width="50%" valign="top" align="center">
      <strong>From the website</strong><br>
      xmanagerapp.com shows the current version and its notes, read straight from the latest release.
    </td>
  </tr>
</table>

<p align="center">
  Every release is signed with the original xManager key, so it installs over an older version and keeps your settings.
</p>

<br>

<h2 align="center">How it fits together</h2>

```mermaid
flowchart LR
    A["Website"] --> D["Catalogue"]
    B["Release page"] --> D
    D --> E["Downloads tab"]
    E --> F["Signature check"]
    F --> G["Android installer"]
    F --> H["Refused with a reason"]
    G --> I["Installed build"]
```

<p align="center">
  The catalogue is the only list the app reads. A build shows up there once the APK is uploaded, and the signature check is what stands between a download and your phone.
</p>

<br>

<h2 align="center">Quick start</h2>

1. Clone the repository.
2. Open the project in Android Studio, or use the command line from the project root.
3. Add `keystore.properties` if you want a signed release build. A debug build needs nothing.
4. Build it, install it, and try the part you changed for real.

<h2 align="center">Build</h2>

You need JDK 17 and the Android SDK with platform 36.

```
git clone https://github.com/Team-xManager/xManager.git
cd xManager
./gradlew assembleRelease
```

On Windows use `gradlew.bat assembleRelease`. The APK lands in `app/build/outputs/apk/release/`.

For a quick build that needs no signing key at all:

```
./gradlew assembleDebug
```

Release builds read their signing details from `keystore.properties` in the project root. That file is not in the repo, so a fresh clone builds unsigned until you add your own:

```
storeFile=keystore/your-key.p12
storeType=PKCS12
keyAlias=your-alias
storePassword=your-password
keyPassword=your-password
```

Downloads only work when the link is signed, and the signing key is not in the source. A local build reads it from `secrets.properties` in the project root, next to `keystore.properties`:

```
downloadSecret=your-secret-here
```

That file is ignored by git. A build without it still compiles, but it cannot sign links and every download comes back refused. GitHub Actions reads the same value from the `DOWNLOAD_SECRET` repository secret.

GitHub Actions runs the same build on every push to `dev` and `main`. The workflow reads the key from repository secrets, prints the certificate fingerprint in the log, and attaches the finished APK to the run as an artifact. If the secrets are missing it warns and builds unsigned rather than failing.

<h2 align="center">Project structure</h2>

<ul>
  <li><code>app/src/main/java/com/xc3fff0e/xmanager/</code> - the Kotlin source, split by feature and data layer</li>
  <li><code>app/src/main/res/</code> - layouts, drawables and the 46 language folders beside the English default</li>
  <li><code>app/build.gradle.kts</code> - the app build, the version number and the signing setup</li>
  <li><code>gradle/libs.versions.toml</code> - every dependency version in one place</li>
  <li><code>.github/workflows/</code> - the Android build workflow</li>
  <li><code>.github/assets/</code> - the README banner, dark and light versions</li>
  <li><code>.github/ISSUE_TEMPLATE/</code> - the bug report, idea and out of scope forms</li>
  <li><code>CHANGELOG.md</code> - what changed in each version</li>
  <li><code>RELEASES.md</code> - the tag and publish checklist</li>
  <li><code>CONTRIBUTING.md</code> - how to send code, translations and bug reports</li>
  <li><code>SECURITY.md</code> - how to report a security problem</li>
  <li><code>CODE_OF_CONDUCT.md</code> - the rules for taking part</li>
  <li><code>LICENSE</code> - GPL-3.0</li>
</ul>

<h2 align="center">Branches</h2>

<table>
  <tr>
    <td width="50%" valign="top" align="center">
      <strong>dev</strong><br>
      Work in progress. Send pull requests here. Both branches run the same build, so a broken push shows up straight away.
    </td>
    <td width="50%" valign="top" align="center">
      <strong>main</strong><br>
      Stable code. This is the branch a release is cut from, so it only moves when dev is ready.
    </td>
  </tr>
</table>

<h2 align="center">For contributors</h2>

<p align="center">
  This tracker is for the xManager app. Before you open anything, read the scope rule below.
</p>

<table>
  <tr>
    <td width="50%" valign="top">
      <div align="center"><strong>In scope</strong></div>
      <ul>
        <li>The app itself: screens, navigation, themes and settings</li>
        <li>Downloads: pausing, resuming, cancelling, Wi-Fi only</li>
        <li>Installing a build and the signature check</li>
        <li>The update check and the update dialog</li>
        <li>The in-app browser and the links it opens</li>
        <li>Translations, wording and typos</li>
        <li>The build workflow and the catalogue format</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <div align="center"><strong>Out of scope</strong></div>
      <ul>
        <li>Spotify crashing, freezing or skipping songs</li>
        <li>Lyrics, playback, queues or audio quality</li>
        <li>A login that fails, or a subscription problem</li>
        <li>Asking for a build to be patched or cracked</li>
        <li>Support for Android TV, Wear OS or a car head unit</li>
        <li>Anything that happens after a build is installed</li>
      </ul>
    </td>
  </tr>
</table>

<p align="center">
  Reports outside that list are closed without a reply. The tracker is not a help desk: use <a href="https://t.me/xManagerSupport">Telegram</a> or <a href="https://www.reddit.com/r/xManagerApp/">Reddit</a> for questions and chat.
</p>

<table>
  <tr>
    <td width="50%" valign="top">
      <div align="center"><strong>Before you send a pull request</strong></div>
      <ul>
        <li>Build it and install it. A compile is not the same as a working app.</li>
        <li>Try the part you changed for real, especially downloads and installs.</li>
        <li>One pull request, one thing. A fix and a refactor together is hard to review.</li>
        <li>Send it to <code>dev</code>, not <code>main</code>.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <div align="center"><strong>Keep an eye on</strong></div>
      <ul>
        <li>Keep the style of the code around you. If a file already uses a pattern, follow it.</li>
        <li>Do not commit a keystore, a password or anything from <code>keystore.properties</code>.</li>
        <li>Keep release artifacts out of the repo. CI builds them.</li>
        <li>If you touch a visible screen, say so in the pull request.</li>
      </ul>
    </td>
  </tr>
</table>

<p align="center">
  Translations are just as welcome as code. See <a href="CONTRIBUTING.md">CONTRIBUTING.md</a> for the folder layout and the rules about placeholders.
</p>

<h2 align="center">Privacy and safety</h2>

xManager has no analytics and no crash reporting. It sends nothing about you anywhere.

- The app only talks to the catalogue address, the download server and GitHub, for the update check.
- Links open in the in-app browser, except Discord, the Play Store, and mail or phone links, which hand off to the system.
- The in-app browser cannot reach local files and does not allow mixed insecure content.
- The APK signature is checked before install, so a file that has been swapped is refused.
- Nobody on the team will ever ask for your Spotify login, session cookie or account code. If someone does, they are not us.

<h2 align="center">Credits</h2>

- **xC3FFF0E** - creator and maintainer
- **Sherlock Holmes** - co-founder of the original 2020 app
- Everyone who sent translations, fixes and ideas over the years
- Everyone on the supporters list

<h2 align="center">Community</h2>

- Telegram: https://t.me/xManagerSupport
- Discord: https://discord.gg/V92c5KExpr
- Reddit: https://www.reddit.com/r/xManagerApp/
- Ko-fi: https://ko-fi.com/xc3fff0e

<h2 align="center">License</h2>

GPL-3.0. See [LICENSE](LICENSE).

xManager does not host any audio, and it does not crack anything. It is a download manager for files that are already public. What you do with it is up to you.
