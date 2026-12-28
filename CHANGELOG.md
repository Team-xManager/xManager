# Changelog

All notable changes to xManager. Newest first.

## 6.1

A small release. Nothing new to see in the app itself, the work sits under the hood where it belongs.

### Changed

- The key that signs download links is no longer written in the source. A local build reads it from `secrets.properties`, which is not tracked, and GitHub Actions reads it from a repository secret
- The link key was replaced with a new one. The previous key is still accepted for now, so people on 6.0 keep downloading while they update
- Leftover internal names from the old build of the app were cleaned up, so everything reads xManager

## 6.0

The big one. The whole app was written again from scratch in Kotlin with Jetpack Compose, so the old Java and Sketchware source is gone.

### Added

- A new interface built with Compose, with four themes: System, Light, Dark and AMOLED
- Pause and resume for downloads. Resuming asks the server only for the bytes still missing
- Signature check before install, so a swapped or repacked file is refused with a plain reason
- Built-in installer, so the file goes straight to Android without a file manager
- Wi-Fi only downloads, and custom catalogue addresses that are tried before the built-in one
- Settings backup and restore to a file
- A supporters screen listing everyone who donated on Ko-fi
- An in-app browser, so links open inside xManager instead of kicking you out to a browser
- 46 translations, including right-to-left layouts for Arabic, Hebrew, Persian and Urdu

### Changed

- Updates are checked inside the app and the download lands in your Downloads tab
- Interstitial ads appear far less often than before
- The language picker is now a proper list you can scroll, with English as the default

### Removed

- The stale catalogue warning. Cached catalogues now load quietly
- The master switch on the ads card. Each ad format has its own switch now
- The old Java source and the Sketchware project

## 5.9

Released 15 August 2025. Notes taken from the release page.

- Added: other patches removed
- Lite patched
- Removed: experimental patches
- Removed: download manager
- Removed: other app settings
- Removed: unnecessary permissions
- Various bugs fixed, optimizations, and improvements
