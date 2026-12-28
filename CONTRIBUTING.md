# Contributing to xManager

Thanks for wanting to help. This page covers the three things people usually send: code, translations and bug reports.

## What belongs here

This repository is for the **xManager app**: the app itself, its downloads, its installer, its update check, its settings, its themes, its in-app browser and its translations.

It is not for Spotify. We do not build Spotify, we do not patch it and we cannot change how a modified build behaves once it is installed. Reports about a build crashing, songs not playing, lyrics missing, a login that fails or a subscription problem are closed without a reply.

The same goes for pull requests. A change that tries to work around a Spotify problem, or that edits anything outside the app, is closed. If you are not sure whether your idea belongs here, open an issue and ask first.

Questions, chat and general help belong on Telegram (https://t.me/xManagerSupport) or Reddit (https://www.reddit.com/r/xManagerApp/), not in the tracker.

## Before you start

- Open an issue first if you plan to change something big, so we can agree on the approach before you write a lot of code.
- Keep the style of the code around you. If a file already uses a pattern, follow it.
- One pull request should do one thing. A fix and a refactor in the same request is hard to review.

## Branches

Send pull requests to the **`dev`** branch. That is where new work lands. `main` holds stable code and only gets updated when `dev` is ready.

## Reporting a security problem

Do not open a public issue for a security problem. Send it to **support@xmanagerapp.com** with "security" in the subject. See [SECURITY.md](SECURITY.md) for what to include.

## Code changes

1. Fork the repo and clone your fork.
2. Create a branch from `dev`, for example `fix-download-pause`.
3. Make your change.
4. Build it and run it on a phone or an emulator. If your change touches downloads or installs, try it for real.
5. Push your branch and open a pull request against `dev`. Say what the change does and how you tested it.
6. If the change is something a user will notice, add a line to `CHANGELOG.md` under the next version.

Useful checks before you open the pull request:

```
./gradlew assembleRelease
```

On Windows use `gradlew.bat assembleRelease`. The build must pass. If you can, also build a debug version and install it, since a compile is not the same as a working app.

If your change touches downloads, you also need a link signing key in `secrets.properties` at the project root. It is not in the repo, so ask a maintainer for the value, and never commit it.

## Translations

Every language lives in its own folder under `app/src/main/res/`:

```
app/src/main/res/values/strings.xml          English, the default
app/src/main/res/values-de/strings.xml       German
app/src/main/res/values-gu/strings.xml       Gujarati
```

To add a language:

1. Copy the English folder's `strings.xml` into a new folder named `values-<code>`, using the ISO language code. Regions use a hyphen and a capital letter, like `values-zh-rTW`.
2. Translate the values. Leave the keys alone.
3. Leave the placeholders alone. `%1$s`, `%1$d` and `%2$s` must stay in the translation, in the same order.
4. Add the language to the picker in `SettingsGeneral.kt`, in the same list as the others.
5. Open a pull request against `dev`.

A few things to watch:

- Do not translate `app_name`, the AdMob IDs, or the names of other products like GitHub, Discord or Telegram.
- Keep `\n\n` where it is. Some of the longer descriptions use it for paragraph breaks.
- If a value contains an apostrophe, escape it as `\'`, or Android will refuse to build.
- Read the whole file once before you send it. Machine translation tends to sound stiff, and a quick pass by a human makes a real difference.

If you only want to fix one wrong word in an existing language, that is welcome too. You do not need to touch the rest.

## Bug reports

Please include:

- Your phone and Android version
- The xManager version, from Settings then About
- What you did, what you expected, and what happened instead
- A screenshot or a screen recording if the problem is visual
- Logcat output if you can get it

## Asking questions

- Check the [wiki](https://www.reddit.com/r/xManagerApp/wiki/index) and the [FAQ](https://xmanagerapp.com/faq) first.
- Telegram: https://t.me/xManagerSupport
- Discord: https://discord.gg/V92c5KExpr
- Reddit: https://www.reddit.com/r/xManagerApp/

Please do not send account details, logins or session codes to anyone. Nobody on the team will ever ask for them.

## Code of conduct

This project follows the [Code of Conduct](CODE_OF_CONDUCT.md). By taking part, you agree to it.
