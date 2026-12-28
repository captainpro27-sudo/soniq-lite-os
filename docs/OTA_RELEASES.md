# OTA Release Publishing Guide

This public repository is the intended update feed for SONIQ Lite OS.

## Current state

- The TV's Android 4.4.4 HTTPS test passed with Conscrypt 2.5.2, TLS 1.2 and bundled CA roots in Lite OS v1.1.4.
- The v1.1.5 Android app contains a GitHub release checker and an APK downloader/verifier, but **does not install updates**.
- No downloadable releases have been published yet. Do not advertise OTA support as complete until an end-to-end test passes.

## Configure on the TV

In Lite OS v1.1.5, open **System / recovery > Software update > Configure repository** and enter:

`captainpro27-sudo/soniq-lite-os`

Use **Check for updates** after publishing a stable release.

## Requirements for a downloadable update

The v1.1.5 client retrieves:

`https://api.github.com/repos/captainpro27-sudo/soniq-lite-os/releases/latest`

A compatible GitHub release must:

1. Be published, not draft or prerelease.
2. Have a release body containing an exact line: `SONIQ_VERSION_CODE: 49` (replace 49 with the new integer Android versionCode).
3. Include exactly one release asset named `soniq-lite.apk`. Upload the **compiled APK**, not the Android Studio source ZIP.
4. Contain a valid GitHub API asset SHA-256 `digest` field. Check the release asset API response; otherwise v1.1.5 will reject it.
5. Contain an APK with package ID `org.soniqlite`, Android versionCode equal to that release-body code, and **the same signing certificate as the APK already installed on the TV**.
6. Use a versionCode higher than the TV's installed versionCode. v1.1.5 is code 48, so a download test from v1.1.5 requires code 49 or greater.

Example release:

- Tag: `v1.1.6`
- Title: `SONIQ Lite OS v1.1.6 — OTA download test`
- Release notes first line: `SONIQ_VERSION_CODE: 49`
- Release asset filename: `soniq-lite.apk`

The tag itself does not control the installed version comparison: the client uses the release-body code.

## How to publish on GitHub

1. Build the APK locally with the **same signing key** used for the TV's installed Lite OS.
2. Verify its package ID, versionCode, signing certificate, and intended behavior locally.
3. Go to the repository's **Releases** page and choose **Draft a new release**.
4. Create/select the matching tag, add the notes with the required version-code line, attach the compiled APK renamed `soniq-lite.apk`, and publish as a normal release.
5. Verify GitHub's API returns the release and the APK digest. Only then test **Check for updates** and **Download update** on the TV.
6. Keep your current working TV APK and Recovery Guard backup. The v1.1.5 TV client does not install updates yet.

## Security and privacy

Never commit or upload keystores, signing passwords, personal credentials, firmware dumps, user configuration, device backups, or private logs. Keep signed update APKs and carefully reviewed source files only.

Do not disable TLS validation or bypass signature checks to make a download work. Do not publish an APK built with a different debug signing key as a compatible update.

A successful download does **not** mean on-TV installation is available. Installation and recovery are separate milestones.
