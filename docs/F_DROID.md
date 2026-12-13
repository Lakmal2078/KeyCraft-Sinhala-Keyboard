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
- Prepared app version: `1.4.6` (`versionCode` 11)

## Review checklist

Use [the metadata file](fdroiddata/com.lakmal.keycraftsinhala.yml) as the single source of build metadata. It pins the released v1.4.6 source, not a development branch. Keep this pin until the next tag and signed APK are verified.

1. Check whether an entry for this application ID already exists in fdroiddata.
2. Copy the YAML into its metadata directory and run the following from the fdroiddata checkout.

```sh
fdroid lint com.lakmal.keycraftsinhala
fdroid build --test com.lakmal.keycraftsinhala:11
```

3. Verify that the output package, version name and version code match the pinned source. Review the source scanner findings, dictionary licenses and upstream attribution before submission.
4. Explain how the direct Sinhala layout, offline Singlish candidates and personal dictionary work. Internet access supports optional dictionary downloads.

Metadata lint passed and the source scanner reported no problems for code 11. Local fdroidserver 2.2.1 stopped before compilation because its Gradle checksum list lacks 8.14.3. Retry with an updated F-Droid build environment that verifies this distribution before submitting. An F-Droid build signed with a different certificate cannot update a GitHub installation in place.
