# SONIQ Lite OS

Custom Android 4.4.4 launcher for a SONIQ S55V16A-AU REV. A TV, focused on automatic full-screen HDMI3 / Steam Deck use.

## Project status

- **v1.0.0:** TV-tested stable launcher baseline. The original SONIQ launcher APK is retained as a recovery option; Android, MStar TV services, and original firmware are still used.
- **v1.1.4:** TV-tested secure HTTPS connectivity using Conscrypt 2.5.2 and a bundled CA trust store.
- **v1.1.5:** OTA GitHub update checking and verified APK downloading are implemented, but on-TV installation and an end-to-end download test are still pending.

## OTA updates

The TV updater uses releases published in this repository. Configuration identifier:

`captainpro27-sudo/soniq-lite-os`

**[Read the OTA release publishing guide](docs/OTA_RELEASES.md)** for the required release metadata, `soniq-lite.apk` asset name, matching signing certificate, and version codes.

The repository has **no published OTA releases yet**. Never publish signing keys, passwords, private firmware dumps, or user data.

This project replaces the launcher, **not** the entire TV firmware. Recovery from a failed firmware flash has not been validated.
