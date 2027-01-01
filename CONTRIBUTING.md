# Contributing

Contributions to KeyCraft Sinhala Keyboard are welcome, including bug reports, Sinhala vocabulary reviews, accessibility improvements, tests, documentation, and code changes.

## Development requirements

- Android Studio (recommended) or terminal Gradle wrapper (`./gradlew`)
- JDK 17
- Android SDK with `platform-tools`, `platforms;android-36`, and `build-tools;36.0.0`
- Python 3.11+ (layout checks, dictionary generation, Sinhala generator tests)
- Node.js 20+ (landing-page tests)

If Gradle cannot locate the Android SDK automatically, set `ANDROID_HOME` or `ANDROID_SDK_ROOT`.

## Build

```sh
./gradlew assembleDebug
```

Debug APK path: `build/outputs/apk/debug/KeyCraft-Sinhala-Keyboard-debug.apk`.

Install onto a connected device with USB debugging enabled:

```sh
./gradlew installDebug
```

No Android NDK or native library build is required. The app uses the pure-Java `Cdict` reader under `srcs/java/juloo/cdict/`; legacy files under `vendor/` are unused.

## Verification checklist before opening a pull request

Run the checks relevant to your change (full reference in [docs/TESTING_AND_CI.md](docs/TESTING_AND_CI.md)):

```sh
# 1. Android unit tests, JaCoCo coverage, and Lint
./gradlew test jacocoTestReport lintDebug lintRelease

# 2. Layout, contrast, and Sinhala dictionary checks
python3 check_layout.py
python3 check_theme_contrast.py
python3 gen_sinhala_dict.py --check
python3 scripts/run_sinhala_python_tests.py

# 3. Landing-page tests (when touching docs/ or scripts/)
node --test scripts/test-website.mjs

# 4. Instrumentation tests (when a device/emulator is connected)
./gradlew connectedDebugAndroidTest
```

If you modify `gen_sinhala_phonetic_layout.py` or `srcs/layouts/`, also verify generated layout files stay in sync:

```sh
python3 gen_layouts.py
python3 gen_sinhala_phonetic_layout.py
git diff --exit-code -- res/values/layouts.xml srcs/layouts/sinhala_phonetic.xml
```

## Branch, commit, and pull request rules

- Branch off `main` using a descriptive name (`feat/...`, `fix/...`, `perf/...`, `refactor/...`, `docs/...`, `ci/...`). Never push directly to `main`.
- Use focused, conventional commits (`feat(sinhala): ...`, `fix(a11y): ...`, `docs: ...`).
- Keep each pull request scoped to one logical change and list the exact verification commands you ran.
- Add or update unit/instrumentation tests whenever you change runtime behavior, parsers, preferences, or generators.
- Include light and dark screenshots for visual UI changes when practical.
- Never commit signing keys, passwords, `.env` files, personal data, or local build directories.
- Use synthetic text for all keyboard examples, test fixtures, and screenshots.
- All 8 required status checks on `main` (documented in [docs/TESTING_AND_CI.md](docs/TESTING_AND_CI.md)) must pass before merge.

## Architecture and style references

- [Android IME architecture](docs/ARCHITECTURE.md)
- [Sinhala transliteration architecture](docs/SINHALA_ARCHITECTURE.md)
- [Custom XML layout specification](doc/Custom-layouts.md)
- [Special key values reference](doc/Possible-key-values.md)
- [Community code of conduct](CODE_OF_CONDUCT.md)

## Fonts

The bundled keyboard icon font is checked in at `assets/special_font.ttf`. Install FontForge only when editing glyphs under `srcs/special_font/`, then run `./gradlew buildKeyboardFont`.

## Reporting bugs and security issues

- **Bugs**: open an issue in the [GitHub issue tracker](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/issues) with Android version, device model, reproduction steps, and non-sensitive logs.
- **Security**: follow [SECURITY.md](SECURITY.md) for private vulnerability reporting.

## License

By submitting a contribution, you agree that it may be distributed under the project's [GNU GPL-3.0 license](LICENSE), subject to applicable third-party notices in [docs/THIRD_PARTY_NOTICES.md](docs/THIRD_PARTY_NOTICES.md).
