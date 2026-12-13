# Reporting a security issue

Use [GitHub private reporting](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/security/advisories/new) for issues involving typed text, clipboard history, dictionary downloads, or release integrity. Please wait for a coordinated fix before publishing technical details.

Include the KeyCraft version and version code, Android version, input layout, expected behavior and steps using invented text. Remove passwords, real messages, clipboard contents and identifiers from screenshots and logs. Never attach a signing key.

## Checking a download

Get the APK and its matching `.sha256` file from the same [GitHub release](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest). Run these commands from the download directory with Android Build Tools available.

```sh
sha256sum -c KeyCraft-Sinhala-Keyboard-release.apk.sha256
apksigner verify --print-certs KeyCraft-Sinhala-Keyboard-release.apk
```

Compare the signer certificate SHA-256 with a previously trusted KeyCraft APK. A file checksum only verifies that the bytes match. Stop installation if verification fails or the signer changes unexpectedly.
