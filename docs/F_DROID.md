# F-Droid submission preparation

## Source build

The release variant builds cleanly without the maintainer's private signing key. F-Droid builds the unsigned release APK from source and signs it with the F-Droid repository key after verification.

```sh
./gradlew --no-daemon assembleRelease
```

Expected artifact:
`build/outputs/apk/release/KeyCraft-Sinhala-Keyboard-release-unsigned.apk`

The maintainer's signed release workflow remains in `build_release.sh`. Never commit a release keystore or signing credentials.

Standard builds use checked-in offline dictionary assets. Sinhala dictionary generation reads `srcs/dictionaries/si_LK.dic` and `srcs/dictionaries/si_reviewed.tsv`; upstream license notices live in `srcs/dictionaries/README.md` and `docs/THIRD_PARTY_NOTICES.md`.

## App details

- Application ID: `com.lakmal.keycraftsinhala`
- License: `GPL-3.0-only`
- Website: <https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/>
- Source: <https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard>
- Issue tracker: <https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/issues>
- Prepared app version: `1.4.10` (`versionCode` 15) - tag `v1.4.10`, commit `7434c875fea2c36f0444bf92036907f50a69b575`

## Review checklist

Use [the metadata file](fdroiddata/com.lakmal.keycraftsinhala.yml) as the single source of F-Droid build metadata. Keep the pinned commit aligned with a tagged, verified release.

1. Confirm whether an entry for `com.lakmal.keycraftsinhala` already exists in upstream `fdroiddata`.
2. Copy `docs/fdroiddata/com.lakmal.keycraftsinhala.yml` into the `fdroiddata/metadata/` directory and run:

```sh
fdroid lint com.lakmal.keycraftsinhala
fdroid build --test com.lakmal.keycraftsinhala:15
```

3. Verify the output package ID, `versionName`, and `versionCode` match the pinned tag, and review source-scanner output, dictionary licenses, and upstream attribution.
4. Document that direct Sinhala typing, Singlish suggestions, and personal words work offline, and `INTERNET` is used only for optional SHA-256-verified dictionary downloads.

## Verified test build

The **F-Droid source build and full lint** workflow (`.github/workflows/verify-fdroid.yml`) runs automatically on pull requests modifying `docs/fdroiddata/**` or `scripts/check_fdroid.sh` and can be dispatched manually. To run the same check locally on Ubuntu 24.04 x86-64 with JDK 17, `fdroidserver`, `curl`, `unzip`, and Android SDK Platform 36 + Build Tools 36.0.0 (`ANDROID_HOME` set):

```sh
bash scripts/check_fdroid.sh
```

The script verifies the pinned Gradle 9.6.0 distribution SHA-256 before extraction and builds inside an isolated temporary directory without modifying system configuration.
