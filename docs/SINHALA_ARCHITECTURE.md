# Sinhala transliteration and layout architecture

KeyCraft supports two distinct Sinhala input pipelines that remain separate by design:

1. **Singlish transliteration** parses Latin phonetic sequences (such as `ka`, `kaa`, `niwaradhi`, `aayuboovan`) into Sinhala Unicode candidates.
2. **Direct Sinhala layout** maps physical key positions, Shift layers, and modifier maps directly to Sinhala letters, vowel signs, virama, and joiners.

## Runtime Singlish and suggestion flow

```text
Key event
  -> KeyEventHandler.send_text()
  -> Literal mode (default: literal_singlish=true):
       inserts Latin letters into editor; Suggestions ranks Sinhala candidates;
       tapping a candidate replaces the Latin word with Sinhala; Space keeps Latin
  -> Live composing mode (literal_singlish=false):
       appends ASCII letters to composing buffer; InputConnection.setComposingText()
       shows live Sinhala preview; Space or candidate selection commits Sinhala

Suggestions.currently_typed_word()
  -> Fast synchronous O(1) candidates:
       SinglishLexicon exact lookup + PhoneticParser + PersonalWords + quick tools
  -> Background async Cdict lookup (guarded by AtomicLong generation counter):
       assets/dict/si.dict (Cdict binary trie) + assets/dict/si_aliases.tsv
  -> Next-word ranking:
       SinhalaPredictionEngine (1-word and 2-word contexts) + SinhalaLearner (CE storage)
```

Sensitive editors (`is_sensitive_input`, including password fields and `IME_FLAG_NO_PERSONALIZED_LEARNING`) disable Sinhala transliteration, suggestions, surrounding-text word reads, and local learning.

## Modular components

| Component | Path | Role |
| --- | --- | --- |
| Facade | `srcs/java/com/lakmal/keycraftsinhala/SinhalaTransliterator.java` | Public transliteration API delegating to the modular `transliteration/` package. |
| Phonetic parser | `srcs/java/com/lakmal/keycraftsinhala/transliteration/PhoneticParser.java` | Greedy phonetic matching for independent vowels, consonants, dependent vowel signs, aspirated/nasal forms, and conjuncts (`ක්‍ර`, `ක්ෂ`, `ර්‍ය`). |
| Rule index | `srcs/java/com/lakmal/keycraftsinhala/transliteration/PhoneticRuleSet.java` | O(1) first-character ASCII bucket table sorted longest-first with zero per-match allocations. |
| Normalizer | `srcs/java/com/lakmal/keycraftsinhala/transliteration/SinglishNormalizer.java` | Case normalization, repeated-character handling, and phonetic variant expansion. |
| Externalized lexicon | `srcs/java/com/lakmal/keycraftsinhala/transliteration/SinglishLexicon.java` | Loads `si_common_words.tsv` (1,369 entries) and `si_common_phrases.tsv` (7 phrases) from `srcs/resources/com/lakmal/keycraftsinhala/transliteration/` using R8-safe absolute classpath paths. |
| Context prediction & learning | `SinhalaPredictionEngine.java`, `SinhalaLearner.java`, `PersonalWords.java` | Offline next-word prediction and locally learned transitions/personal words (Credential-Encrypted storage). |
| Compiled trie dictionary | `assets/dict/si.dict`, `assets/dict/si_aliases.tsv`, `gen_sinhala_dict.py` | Offline-generated `Cdict` trie combining vendored vocabulary with `APPROVED` rows in `srcs/dictionaries/si_reviewed.tsv`. |

## Physical Sinhala layout generation flow

```text
gen_sinhala_phonetic_layout.py
  -> parses srcs/layouts/latn_qwerty_us.xml
  -> applies transitions and extra-character placements
  -> applies Sinhala key-level mapping and modifier maps
  -> escapes combining Unicode signs as numeric XML entities
  -> writes srcs/layouts/sinhala_phonetic.xml as UTF-8
  -> CI verifies git diff --exit-code on the generated XML
```

The generator requires Python 3.11 or newer (`StrEnum`). It raises `LayoutGenError` on transition conflicts and `TypeError` on malformed escape-list entries.

## Documented transliteration baselines

| Latin input | Expected Unicode |
| --- | --- |
| `ka` | ක |
| `kaa` | කා |
| `ki` | කි |
| `ku` | කු |
| `ke` | කෙ |
| `ko` | කො |
| `sinhala` | සිංහල |
| `kramaya` | ක්‍රමය |
| `vyanjana` | ව්‍යංජන |
| `niwaradhi` | නිවැරදි |
| `aayuboovan` | ආයුබෝවන් |

## Adding a mapping or word safely

1. **Systematic phonetic rule**: prefer the smallest rule in `PhoneticRuleSet` rather than a per-word override when a rule applies across all consonants. Keep longer multi-character rules ahead of shorter prefixes (for example `aae` before `ae`, `chh` before `ch`).
2. **Reviewed vocabulary / alias**: add an entry to `srcs/dictionaries/si_reviewed.tsv` (for `si.dict` / `si_aliases.tsv`) or `srcs/resources/com/lakmal/keycraftsinhala/transliteration/si_common_words.tsv` (for exact Singlish transliteration lexicon).
3. **Physical layout key**: edit `gen_sinhala_phonetic_layout.py`, regenerate `srcs/layouts/sinhala_phonetic.xml`, and inspect the XML diff.
4. **Tests**: add assertions in the matching `test/sinhala/*Test.java` suite (including uppercase/autocapitalization, punctuation, and adjacent-vowel edge cases) and run all verification commands in [docs/TESTING_AND_CI.md](TESTING_AND_CI.md).

## Related documentation

- [Android IME architecture](ARCHITECTURE.md)
- [Testing and CI guide](TESTING_AND_CI.md)
- [100-sentence Sinhala Top-3 benchmark](SINHALA_TOP3_BENCHMARK.md)
- [Dictionary sources and licenses](../srcs/dictionaries/README.md)
