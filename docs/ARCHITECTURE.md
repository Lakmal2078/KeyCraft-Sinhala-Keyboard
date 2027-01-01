# KeyCraft Android IME architecture

KeyCraft Sinhala Keyboard is an offline-first Android Input Method Service (`minSdk = 29`, `targetSdk = 36`) written in Java with zero native `.so` libraries and zero analytics SDKs. This document describes the runtime package boundaries, threading model, storage layout, and accessibility/privacy invariants.

## Runtime overview

```mermaid
flowchart TD
    IME["Keyboard2 (InputMethodService)"]
    IME --> SWH["ime/SoftInputWindowHelper"]
    IME --> K2V["Keyboard2View + view/KeyAccessibilityLabels"]
    IME --> KEH["KeyEventHandler + input/MacroEvaluator"]
    IME --> PANES["EmojiGridView / StickerGifHelper / ClipboardHistoryView / ClipboardPinView"]
    KEH --> SUG["suggestions/Suggestions + SuggestionPolicy + CandidatesView"]
    SUG --> SIN["SinhalaTransliterator + transliteration/* + SinhalaPredictionEngine"]
    SUG --> DICT["dict/Dictionaries + juloo/cdict/Cdict"]
    UI["LauncherActivity / SettingsActivity / DictionariesActivity"] --> CFG["Config + config/ThemeCatalog + config/ConfigMigrations"]
    UI --> DL["dict/DictionaryDownloader -> dict/Dictionaries"]
```

## Package boundaries

| Package / path | Responsibility |
| --- | --- |
| `com.lakmal.keycraftsinhala` | Core IME shell (`Keyboard2`), key rendering and touch handling (`Keyboard2View`, `Pointers`, `Gesture`, `Theme`, `PatternKeyArt`), input dispatch (`KeyEventHandler`, `Autocapitalisation`, `CurrentlyTypedWord`), clipboard and panes (`ClipboardHistoryService`, `PinnedClipboardStore`, `ThumbnailLoader`, `Emoji`, `EmojiGridView`, `StickerGifHelper`), and activities (`LauncherActivity`, `SettingsActivity`, `ThemePicker`). |
| `com.lakmal.keycraftsinhala.config` | Single-source theme catalog (`ThemeCatalog`: style ID resolution, legacy theme migration, `ThemePicker` categorization) and preference schema migrations (`ConfigMigrations`). `Config` acts as the runtime facade. |
| `com.lakmal.keycraftsinhala.dict` | Dictionary storage and installation (`Dictionaries`, `LoadedDictionary`), HTTPS download and SHA-256 verification (`DictionaryDownloader`, `BoundedInputStream`), and UI (`DictionariesActivity`, `DictionaryListView`, `DictionarySwitcher`, `SupportedDictionaries`, `SinhalaDictionaryDigest`). |
| `com.lakmal.keycraftsinhala.ime` | `SoftInputWindow` layout parameter and edge-to-edge system bar inset helpers (`SoftInputWindowHelper`). |
| `com.lakmal.keycraftsinhala.input` | Async macro evaluation (`MacroEvaluator`). |
| `com.lakmal.keycraftsinhala.prefs` | Zero-dependency `android.preference` widgets (`LayoutsPreference`, `ExtraKeysPreference`, `CustomExtraKeysPreference`, `ColorPickerPreference`, `IntSlideBarPreference`, `SlideBarPreference`, `ListGroupPreference`). |
| `com.lakmal.keycraftsinhala.suggestions` | Candidate bar UI (`CandidatesView`), pure candidate visibility and terminal-package policy (`SuggestionPolicy`), and async suggestion ranking (`Suggestions`). |
| `com.lakmal.keycraftsinhala.transliteration` | Modular Singlish parser and lexicon (`PhoneticParser`, `PhoneticRule`, `PhoneticRuleSet`, `SinglishNormalizer`, `SinglishLexicon`, `TransliterationCandidate`, `TransliterationConfig`, `TransliterationResult`). |
| `com.lakmal.keycraftsinhala.view` | Spoken TalkBack label resolution (`KeyAccessibilityLabels`). |
| `juloo.cdict` | Pure-Java binary trie dictionary reader (`Cdict`) with structural DoS guards. |
| `srcs/resources/com/lakmal/keycraftsinhala/transliteration/` | Externalized Singlish lexicon TSV files (`si_common_words.tsv`, `si_common_phrases.tsv`) loaded via R8-safe absolute classpath paths. |

## Threading and performance model

- **Main (UI) thread**: handles touch events, `Keyboard2View.onDraw()`, `InputConnection` commits, and lightweight synchronous O(1) suggestions (exact `SinglishLexicon` lookup, `PhoneticParser`, quick calculator, smart snippets, clipboard suggestion).
- **Dictionary and startup I/O (`Keyboard2` background executor)**: preloads bundled `si.dict`, `si_aliases.tsv`, and `Emoji.init()` off the UI thread after `onCreate()`.
- **Async suggestions (`Suggestions` single-thread executor)**: runs heavier `Cdict.suffixes()` and edit-distance queries off the UI thread, guarded by a monotonic `AtomicLong` generation counter so stale responses never overwrite newer keystrokes.
- **Dictionary downloads (`DictionaryDownloader` daemon executor)**: runs HTTPS fetches, `BoundedInputStream` (32 MB compressed cap), gzip decompression, SHA-256 verification, `Cdict.of_bytes()` validation, and atomic `.tmp` + `fsync` + rename installs off the UI thread.
- **Media and pinned storage (`ThumbnailLoader`, `ClipboardPinView`, `StickerGifHelper`)**: decodes scaled clipboard thumbnails (two-pass `inJustDecodeBounds`, max 8,192 px), loads AndroidKeyStore AES-256-GCM pinned clips, and renders PNG stickers on background threads.
- **Memory trimming (`Keyboard2.onTrimMemory()`)**: evicts non-active cached `Cdict` dictionaries (`Dictionaries.trimMemory()`), `ThumbnailLoader.clear()`, and `PatternKeyArt.clearAllCaches()` under memory pressure.

## Storage, Direct Boot, and privacy boundaries

KeyCraft sets `android:directBootAware="true"` on the IME service and `android:allowBackup="false"` on the application.

| Data category | Storage location | Encryption / retention |
| --- | --- | --- |
| Keyboard settings | Device-Protected `SharedPreferences` (`DirectBootAwarePreferences`) | Available during Direct Boot before user unlock; excluded from cloud backup. |
| Learned Sinhala transitions & personal words | Credential-Encrypted `SharedPreferences` (`DirectBootAwarePreferences.get_learned_prefs()`) | Readable only after user unlock; wiped via **Settings -> Clear learned Sinhala data**. |
| Recent emojis | `SharedPreferences` (`emoji_last_use`) | Suppressed on `is_sensitive_input`; wiped via **Settings -> Clear learned Sinhala data**. |
| Volatile clipboard history | In-memory list in `ClipboardHistoryService` | Never written to disk; capped at 24h max TTL; 4-8 digit OTPs filtered; thumbnails evicted on clear/expiry/disable. |
| Pinned clipboard entries | `PinnedClipboardStore` (`pinned_aes_gcm_v1`) | AndroidKeyStore AES-256-GCM; bounded to 50 items and 4,096 chars per entry. |
| Downloaded dictionaries | App-private `files/dictionaries/` | Strict locale regex (`^[a-zA-Z]{2,3}(_[a-zA-Z]{2,4})?$`), SHA-256 verified before atomic rename, 64 MB load cap. |

## Accessibility and visual invariants

- **TalkBack virtual keys**: `Keyboard2View` exposes keys through `ExploreByTouchHelper` with O(1) hit-testing, `checkable`/`checked`/localized state descriptions (`Latched`/`Locked`) for modifier keys, descriptive labels via `KeyAccessibilityLabels`, and `announceForAccessibility()` on language switches.
- **Contrast**: `check_theme_contrast.py` enforces WCAG contrast thresholds across 447 static color pairs across all 32 curated themes, including action keys and active pill tabs (`?attr/colorLabelActivated`). `Theme.getContrastColor()` uses WCAG 2.1 relative luminance.
- **Ergonomics**: toolbar and pane controls enforce 48dp minimum touch targets (`HorizontalScrollView` quick toolbar, emoji search, clipboard toggle, ThemePicker search), clamped `Configuration.fontScale` label scaling (`0.85x-1.35x`), system touch-feedback respect in `VibratorCompat`, and reduced-motion detection in `LauncherActivity.shouldRunAnimations()`.

## Related documentation

- [Sinhala transliteration architecture](SINHALA_ARCHITECTURE.md)
- [Testing and CI guide](TESTING_AND_CI.md)
- [Bilingual privacy policy](privacy.html)
- [Security policy](../SECURITY.md)
