## What this changes

<!-- One or two lines. Say what is different after this change. -->

## Scope

- [ ] This pull request is about the **xManager app** only
- [ ] It does not touch Spotify, a modified Spotify build, or anything that happens after a build is installed
- [ ] It does not add a workaround for a Spotify problem (crashes, playback, lyrics, logins, subscriptions)

Pull requests outside the app are closed. If you are not sure whether your change belongs here, open an issue first and ask.

## How I tested it

<!-- Say what you ran and what you saw. "It compiles" is not a test. -->

- [ ] I built it and installed it on a phone or emulator
- [ ] I tried the part I changed, for real
- [ ] I am sending this to `dev`, not `main`

## Checklist

- [ ] One pull request, one thing
- [ ] The build passes (`./gradlew assembleRelease`)
- [ ] No keystore, password or `keystore.properties` in the diff
- [ ] No build artifacts or APKs committed
- [ ] I added a line to `CHANGELOG.md` if a user will notice the change
- [ ] If I touched a translation, the placeholders (`%1$s`, `%1$d`) and the keys are unchanged
