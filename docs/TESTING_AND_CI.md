# Testing and CI guide

This guide lists every local test command, coverage and lint task, and GitHub Actions workflow used to validate KeyCraft Sinhala Keyboard.

## Prerequisites

- **JDK 17** (`JAVA_HOME` configured)
- **Android SDK** with `platform-tools`, `platforms;android-36`, and `build-tools;36.0.0` (`ANDROID_HOME` or `ANDROID_SDK_ROOT`)
- **Python 3.11+** (layout checks, dictionary generator, Sinhala generator tests)
- **Node.js 20+** (landing-page script tests)

## Local verification commands

### 1. JVM unit tests and JaCoCo coverage

```sh
./gradlew test jacocoTestReport
```

- Unit tests live in `test/com.lakmal.keycraftsinhala/` and `test/sinhala/`.
- Run a single unit test class with:

```sh
./gradlew testDebugUnitTest --tests com.lakmal.keycraftsinhala.SettingsUiAuditTest
```

- JaCoCo reports are written to:
  - `build/reports/jacoco/jacocoTestReport/jacocoTestReport.xml`
  - `build/reports/jacoco/jacocoTestReport/html/index.html`

### 2. Android Lint

```sh
./gradlew lintDebug lintRelease
```

- Baseline warnings live in `lint-baseline.xml`. Fix new issues rather than expanding the baseline.
- Only regenerate `lint-baseline.xml` with `./gradlew updateLintBaseline` after intentionally cleaning fixed or obsolete entries.

### 3. Android instrumentation and Espresso tests

Connect an Android 10+ device (API 29-36) or start an emulator, then run:

```sh
./gradlew connectedDebugAndroidTest
```

- Instrumentation tests live in `src/androidTest/java/com/lakmal/keycraftsinhala/` and include:
  - `AuditRegressionDeviceTest` (preferences sharing, reset, theme picker screenshots, Sinhala learner persistence, clipboard lifecycle, bundled dictionary validation, calculator punctuation, launcher animation loop and reduced motion)
  - `SettingsAndDictionariesDeviceTest` (Espresso tests for `SwitchPreference` dependencies, `DictionariesActivity` search/empty state, and `ThemePicker`)
  - `ImeLifecycleAndPanesDeviceTest` (48dp touch targets, `HighContrast` tab contrast, `ThumbnailLoader` cache eviction on clipboard clear)
  - `KeyboardAccessibilityTest`, `KeyboardAccessibilityViewTest`, `ClipboardAccessibilityTest`, `LauncherDashboardTest`, `PatternThemeDeviceTest`, `PinnedClipboardStoreTest`, `SinhalaEditorDeviceTest`, `CandidatesViewDeviceTest`, and `SignedReleaseSmokeTest`
- To compile instrumentation tests locally without a device attached:

```sh
./gradlew compileDebugAndroidTestJavaWithJavac
```

### 4. Python layout, contrast, and dictionary checks

```sh
python3 check_layout.py
python3 check_theme_contrast.py
python3 gen_sinhala_dict.py --check
python3 scripts/run_sinhala_python_tests.py
```

- `check_theme_contrast.py` validates 447 WCAG color pairs across all curated themes.
- `gen_sinhala_dict.py --check` confirms `assets/dict/si.dict`, `assets/dict/si_aliases.tsv`, and `SinhalaDictionaryDigest.java` match `srcs/dictionaries/`.
- If you edit `gen_sinhala_phonetic_layout.py`, also verify:

```sh
python3 gen_sinhala_phonetic_layout.py
git diff --exit-code -- srcs/layouts/sinhala_phonetic.xml
```

### 5. Website landing-page tests

```sh
node --test scripts/test-website.mjs
```

### 6. Release R8 build check

```sh
./gradlew assembleRelease
```

Unsigned release APK output: `build/outputs/apk/release/KeyCraft-Sinhala-Keyboard-release-unsigned.apk`. See [R8 release smoke-test checklist](R8_RELEASE_SMOKE_TEST_CHECKLIST.md) before cutting a tagged release.

## GitHub Actions workflows

All workflows live in `.github/workflows/`, pin third-party and GitHub actions to full commit SHAs, disable persisted Git credentials (`persist-credentials: false`), enforce job timeouts, and use `concurrency` groups on PR branches.

| Workflow | File | Triggers | Checks / artifacts |
| --- | --- | --- | --- |
| Android CI and Device Tests | `.github/workflows/android.yml` | Push (`main`), PR, manual (API 29-36 matrix) | Python checks, theme contrast, layout check, website tests, `./gradlew test jacocoTestReport`, Top-3 benchmark report, API 35 emulator `connectedDebugAndroidTest`, theme picker screenshots, failure JUnit/AndroidTest report upload, debug APK. |
| Build APK | `.github/workflows/build-apk.yml` | Push, PR, manual | Assembles and uploads the debug APK (`Build KeyCraft Sinhala Keyboard APK`). |
| Check generated files | `.github/workflows/check-generated.yml` | Push, PR, manual | Verifies `layouts.xml`, layout warnings, `ComposeKeyData.java`, `method.xml`, Sinhala layout generator, and `gen_sinhala_dict.py --check`. |
| Security, Vulnerability and Dependency Scan | `.github/workflows/security-scan.yml` | Push, PR, weekly, manual | Exports release dependencies, runs `lintDebug` + `lintRelease`, scans with Trivy (`CRITICAL,HIGH`), uploads SARIF to GitHub Security. |
| CodeQL SAST | `.github/workflows/codeql.yml` | Push (`main`), PR (`main`), weekly, manual | Java/Kotlin static security analysis (`compileDebugJavaWithJavac`) with SARIF upload. |
| OpenSSF Scorecard | `.github/workflows/scorecard.yml` | Push (`main`), weekly | Supply-chain posture scoring and SARIF upload. |
| F-Droid source build and full lint | `.github/workflows/verify-fdroid.yml` | PR (`docs/fdroiddata/**`, `scripts/check_fdroid.sh`), manual | Runs `scripts/check_fdroid.sh` in an isolated checkout and full baseline-free `lintDebug`. |
| Build and release signed APK | `.github/workflows/make-apk.yml` | Tag `v*`, manual | Builds unsigned release APK, signs in `release-signing` environment, verifies cert SHA-256, smoke-tests across API 29-36 emulators, drafts GitHub Release. |

## Required status checks on `main`

The repository branch ruleset on `main` requires these 8 checks to pass before merge:

1. `test-and-build (35)`
2. `Dependency, Lint & Security Vulnerability Audit`
3. `Build KeyCraft Sinhala Keyboard APK`
4. `Sinhala layout generator and unit tests`
5. `Layout list`
6. `Layout warnings`
7. `method.xml`
8. `Compose key data`
