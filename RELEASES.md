# Release checklist

This is the order we use when a build goes out. Follow it top to bottom and nothing gets missed.

## 1. Bump the version

Open `app/build.gradle.kts` and change two lines:

- `versionName` - the name people see, for example `6.1`
- `versionCode` - a whole number that must always go up, for example `261212`

The version code has to stay above the last one that shipped, otherwise Android refuses the upgrade.

## 2. Write the release notes

Add the notes for this version to `CHANGELOG.md` and to the release body later. Keep it short: what changed, what was fixed, and what was removed.

## 3. Merge into `main`

Send the work from `dev` to `main`. Both branches run the same build, but `main` is what a release is cut from.

## 4. Tag and publish

Create the tag, then publish the release on GitHub. The release needs the APK attached as `xManager.apk`, because the download link on the website and in the app both point at that exact file name.

## 5. Check the build

Wait for the Android Build workflow to finish green on both branches. It restores the signing key from repository secrets, builds the release APK and prints the certificate fingerprint in the log. The fingerprint must match the xC3FFF0E key, or the new build will not install over an older one.

## 6. Add the build to the catalogue

Open the xManager Editor, connect with the Cloudflare token, and add the new APK to the catalogue with its notes. The Editor uploads the file first and then the catalogue, so the app never sees a build that is not there yet.

## 7. Check it live

- Open the app and confirm the update card appears
- Download the build and let it install over the old one
- Open xmanagerapp.com and check the version pill reads the new version. It reads straight from the latest release, so it should already be right.

## Things to remember

- Never commit `keystore.properties`, the `.p12` file or any password. They live in repository secrets only.
- Do not delete an old release. People on older builds still need the file that matches their version code.
- If the build is signed with a different key, stop. Do not publish it.
