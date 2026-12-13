# F-Droid submission preparation

## Source build

The release variant can be built without the maintainer's private signing key.
F-Droid should build the release APK unsigned and apply its own repository
signing key after the source build.

```sh
./gradlew --no-daemon assembleRelease
```

Expected artifact:
`build/outputs/apk/release/KeyCraft-Sinhala-Keyboard-release-unsigned.apk`

The maintainer's signed release workflow remains in `build_release.sh`; it
continues to validate the private signing configuration. Never commit a release
keystore or its credentials.

The standard Android build uses checked-in generated assets. Sinhala dictionary
generation is now offline and reads `srcs/dictionaries/si_LK.dic`; the English
word-list source and both upstream license notices are retained in
`srcs/dictionaries/`.

## App details

- Application ID: `com.lakmal.keycraftsinhala`
- License: `GPL-3.0-only`
- Website: <https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/>
- Source: <https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard>
- Issue tracker: <https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/issues>
- Prepared app version: `1.4.7` (`versionCode` 12)

## Review checklist

Use [the metadata file](fdroiddata/com.lakmal.keycraftsinhala.yml) as the single source of build metadata. It pins the released v1.4.7 source, not a development branch. Keep this pin until the next tag and signed APK are verified.

1. Check whether an entry for this application ID already exists in fdroiddata.
2. Copy the YAML into its metadata directory and run the following from the fdroiddata checkout.

```sh
fdroid lint com.lakmal.keycraftsinhala
fdroid build --test com.lakmal.keycraftsinhala:12
```

3. Verify that the output package, version name and version code match the pinned source. Review the source scanner findings, dictionary licenses and upstream attribution before submission.
4. Explain how the direct Sinhala layout, offline Singlish candidates and personal dictionary work. Internet access supports optional dictionary downloads.

## Verified test build

Run the **F-Droid source build and full lint** workflow manually or run the following on an Ubuntu 24.04 x86-64 host with JDK 17, fdroidserver, curl, unzip, Android SDK Platform 36 and Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory.

```sh
bash scripts/check_fdroid.sh
```

Older fdroidserver installations lack the Gradle 9.6.0 checksum in their launcher. The script verifies the distribution with the pinned SHA-256 before extracting it and points a temporary F-Droid configuration at the verified Gradle executable. It leaves the system installation and global settings unchanged. The temporary directory printed at startup contains the F-Droid test output under `tmp/`.

[The 1.4.7 verification run](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/actions/runs/49148880574) passed metadata lint, source scanning and the F-Droid test build. The resulting APK reported `com.lakmal.keycraftsinhala`, version 1.4.7 and code 12. This test uses a clean checkout on a GitHub runner. F-Droid submission, maintainer review and repository signing are separate steps.
