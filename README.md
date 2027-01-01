<div align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="KeyCraft app icon">
  <h1>KeyCraft Sinhala Keyboard</h1>
  <p><strong>Type Sinhala on Android · සිංහලෙන් ලියන්න</strong></p>
  <p>Direct Sinhala layouts, offline Singlish suggestions, and developer-ready Termux layouts. Free, ad-free, and open source under GPL-3.0.</p>

[![Latest release](https://img.shields.io/github/v/release/Lakmal2078/KeyCraft-Sinhala-Keyboard?color=00796b)](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest)
[![APK downloads](https://img.shields.io/github/downloads/Lakmal2078/KeyCraft-Sinhala-Keyboard/total?label=downloads)](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases)
[![Android CI](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/actions/workflows/android.yml)
[![CodeQL](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/actions/workflows/codeql.yml)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/badge)](https://scorecard.dev/viewer/?uri=github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard)
[![License](https://img.shields.io/badge/license-GPLv3-4254a5)](LICENSE)

**[Download APK (Android 10+)](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest/download/KeyCraft-Sinhala-Keyboard-release.apk)** · **[Release notes](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest)** · **[සිංහල README](README.si.md)** · [Website](https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/) · [Privacy](docs/privacy.html) · [Architecture](docs/ARCHITECTURE.md) · [Testing & CI](docs/TESTING_AND_CI.md)

</div>

[![Five Sinhala keyboard pattern previews](docs/assets/keycraft-patterns.png)](https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/#themes)

**Verify before installing.** Download the [matching SHA-256 checksum](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest/download/KeyCraft-Sinhala-Keyboard-release.apk.sha256) alongside the APK and run `sha256sum -c KeyCraft-Sinhala-Keyboard-release.apk.sha256`. Follow [SECURITY.md](SECURITY.md#checking-a-download) to verify the signing certificate.

## Quick start

1. Install the release APK (Android 10 / API 29 or newer). Open KeyCraft, enable it in Android input-method settings, and select it as your active keyboard.
2. Open any text editor. On a Latin layout, tap **සි / EN** to toggle Singlish suggestions.
3. Type `aayuboovan` and tap **ආයුබෝවන්**. With the default setting (**Keep literal Singlish** enabled), pressing Space preserves the Latin spelling so English words and abbreviations stay intact. Turn **Keep literal Singlish** off in Settings for live Sinhala preview and space-to-commit behavior.
4. For direct Sinhala input, select the Sinhala layout in Settings. Type a consonant before its vowel sign, including visually leading signs: **ක** followed by **ෙ** produces **කෙ**.

| Sinhala Keyboard | Singlish Suggestions | Themes | Dictionaries |
| --- | --- | --- | --- |
| ![Direct Sinhala keyboard screenshot](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Singlish suggestions keyboard screenshot](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Theme picker screenshot](fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) | ![Dictionaries manager screenshot](fastlane/metadata/android/en-US/images/phoneScreenshots/6.png) |

## Key features

- **Sinhala & Singlish typing**: direct Sinhala phonetic layout, offline Singlish transliteration (`assets/dict/si.dict` + externalized Singlish lexicon), next-word context prediction, and a personal Sinhala dictionary (up to 256 locally learned words).
- **Developer & Termux layouts**: built-in 5-row Termux coding layout (`latn_qwerty_us_termux`) with dedicated Esc, Tab, Ctrl, Alt, arrows, and coding symbols, plus corner swipes, custom XML layouts, and split/one-handed/floating modes.
- **32 themes & custom colors**: includes system day/night, Monet, terminal palettes (Dracula, Nord, Tokyo Night, Catppuccin, Gruvbox, Solarized), High Contrast, Sri Lankan themes, and five pattern designs (Dumbara Weave, Honeycomb, School Notebook, Denim Stitch, Planet Orbit) verified against 447 WCAG contrast pairs.
- **Productivity panes**: scrollable quick-action toolbar, offline Emoji/Sticker/GIF pane, cursor and text-edit pane, quick calculator (`(2+3)*4` -> `= 20`), smart snippets, and volatile + encrypted pinned clipboard.
- **Accessibility & ergonomics**: TalkBack virtual keys with modifier state announcements, 48dp minimum touch targets across toolbar and pane controls, clamped `fontScale` label scaling, system haptic-feedback respect, and reduced-motion awareness.

## Themes and pattern designs

Choose from **32 curated themes** in **Settings -> Theme**. Under **Themes -> Patterns**, five custom keycap designs are available:

| Design | Key detail |
| --- | --- |
| Dumbara Weave | Woven diamond bands |
| Honeycomb | Hexagonal keys |
| School Notebook | Ruled paper and a red margin |
| Denim Stitch | Dashed seams on dark fabric |
| Planet Orbit | Rounded keys with an orbital arc |

Set **Key shape** to **Theme**, turn off **Custom colors**, and keep custom corner radius at `0%` to display the full pattern artwork.

## Typing Sinhala

- **Direct Sinhala layout**: Shift selects vowel signs and alternate letters; the number key opens digits and symbols. **EN** switches to Latin keys and **සි** restores the Sinhala layer. Enter consonants before dependent vowels (`ක` + `ෙ` -> `කෙ`). A second vowel sign replaces the first. Type a virama (`්`) followed by another consonant for conjuncts (`ක්ක`, `ත්ත`), or use explicit joiner keys for joined forms. Backspace strips a trailing vowel sign first, then unwinds the last consonant and connector of a cluster.
- **Singlish mode**: **සි / EN** remembers your toggle preference. By default (**Keep literal Singlish** on), Latin text remains in the editor until you tap a suggestion (`niwaradhi` -> `නිවැරදි`, `aayuboovan` -> `ආයුබෝවන්`). When **Keep literal Singlish** is turned off (dependent on **Sinhala transliteration**), the keyboard previews Sinhala live and commits on Space.
- **Candidate strip & personal dictionary**: shows up to 3 suggestions and expands for more. Moving the cursor or pressing Backspace refreshes suggestions for the Sinhala clusters before the cursor. Manage saved words under **Settings -> Personal Sinhala dictionary**, and wipe learned transitions/personal words/recent emojis under **Settings -> Clear learned Sinhala data**.

## Contributing Sinhala vocabulary

Add a UTF-8 TSV row to [`srcs/dictionaries/si_reviewed.tsv`](srcs/dictionaries/si_reviewed.tsv) with columns: `word`, `priority` (1-15, default 12), `singlish_aliases` (comma-separated lowercase ASCII), `source` (`https://` or `repo:`), `license` (SPDX ID), `review` reference, and `status` (`PENDING`, `APPROVED`, or `REJECTED`). Only `APPROVED` rows enter the compiled dictionary and alias file.

Rebuild and verify offline dictionary assets before opening a PR:

```sh
python3 gen_sinhala_dict.py
python3 gen_sinhala_dict.py --check
python3 scripts/run_sinhala_python_tests.py
./gradlew testDebugUnitTest
```

See [dictionary sources and licenses](srcs/dictionaries/README.md) and the [100-sentence Sinhala Top-3 benchmark](docs/SINHALA_TOP3_BENCHMARK.md) for quality baselines.

## Privacy and security

KeyCraft is offline-first and ad-free. Full details are documented in [docs/privacy.html](docs/privacy.html) (English and Sinhala) and [SECURITY.md](SECURITY.md).

- **On-device typing & backups**: Sinhala transliteration, suggestions, personal words, and next-word learning stay strictly on your device in Credential-Encrypted storage. KeyCraft disables Android cloud backup (`allowBackup="false"`) and configures Android to exclude its app data from cloud backup and device-to-device transfer (including keyboard settings, learned words, downloaded dictionaries, and pinned clipboard entries).
- **Sensitive fields**: password and incognito (`IME_FLAG_NO_PERSONALIZED_LEARNING`) fields disable suggestions, learning, word-delete surrounding-text reads, Translate, and `emoji_last_use` persistence.
- **Clipboard protection**: volatile clipboard history stays in memory (capped at 24 hours max TTL), filters likely 4-8 digit OTP codes from history and suggestions, and evicts decoded image thumbnails on clear/expiry/disable. Pinned clips are encrypted at rest with AndroidKeyStore AES-256-GCM (bounded to 50 items / 4,096 characters).
- **Optional dictionary downloads**: the `INTERNET` permission is used only when you download optional dictionaries. Downloads enforce HTTPS, strict locale allowlisting, a 32 MB compressed stream cap before gzip decompression, pinned SHA-256 digest verification (failing closed on tamper), binary `Cdict` trie validation, and atomic file installation.
- **Optional Translate shortcut**: disabled on sensitive fields, capped at 2,000 characters, and prompts for confirmation before opening Google Translate in your browser.

## Build from source

Requirements: **JDK 17**, **Android SDK Platform 36** + **Build Tools 36.0.0**, and **Python 3.11+**. No Android NDK or native dictionary build is required.

```sh
git clone https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard.git
cd KeyCraft-Sinhala-Keyboard
./gradlew assembleDebug
```

Output APK: `build/outputs/apk/debug/KeyCraft-Sinhala-Keyboard-debug.apk`.

Run the core verification suite:

```sh
./gradlew test jacocoTestReport lintDebug
python3 check_layout.py
python3 check_theme_contrast.py
python3 gen_sinhala_dict.py --check
python3 scripts/run_sinhala_python_tests.py
node --test scripts/test-website.mjs
```

See [docs/TESTING_AND_CI.md](docs/TESTING_AND_CI.md) for instrumentation tests, release builds, coverage reports, and CI jobs.

## Documentation index

| Document | Purpose |
| --- | --- |
| [README.si.md](README.si.md) | Sinhala overview, installation, typing guide, and vocabulary workflow |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modular Android IME architecture, packages, threading, and storage boundaries |
| [docs/SINHALA_ARCHITECTURE.md](docs/SINHALA_ARCHITECTURE.md) | Sinhala transliteration pipeline, lexicon assets, and physical layout generator |
| [docs/TESTING_AND_CI.md](docs/TESTING_AND_CI.md) | Unit, instrumentation, Python, website, Lint, JaCoCo, and CI workflow guide |
| [docs/privacy.html](docs/privacy.html) | Bilingual (EN / SI) privacy policy and data-handling summary |
| [doc/Custom-layouts.md](doc/Custom-layouts.md) | XML custom keyboard layout specification |
| [doc/Possible-key-values.md](doc/Possible-key-values.md) | Complete reference of special key names, modifiers, and macros |
| [docs/F_DROID.md](docs/F_DROID.md) | F-Droid reproducible source build and metadata checklist |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Contributor setup, verification checklist, and PR guidelines |
| [SECURITY.md](SECURITY.md) | APK verification and vulnerability disclosure policy |
| [ROADMAP.md](ROADMAP.md) | Current capabilities and planned next steps |

## Troubleshooting

- **Sinhala suggestions not appearing**: verify **Sinhala transliteration** is enabled in Settings and **සි / EN** is toggled to Sinhala on Latin layouts. Suggestions are intentionally hidden in password and incognito fields.
- **Space does not convert Singlish**: **Keep literal Singlish** is enabled by default so English words are not accidentally converted. Tap a suggestion to convert, or disable **Keep literal Singlish** in Settings for space-to-commit.
- **Key vibration stopped**: KeyCraft respects Android's system touch-feedback setting when **Custom vibration** is off. Enable system haptics in Android settings or turn on **Custom vibration** in KeyCraft Settings.
- **Settings closes before unlock**: after a reboot, unlock your device once before opening Settings or accessing Credential-Encrypted learned data.

## Contributing and license

Contributions are welcome; read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before submitting changes.

KeyCraft builds on [Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard) by Julow and contributors and is licensed under [GNU GPL-3.0](LICENSE). See [docs/THIRD_PARTY_NOTICES.md](docs/THIRD_PARTY_NOTICES.md) for third-party attributions.
