# KeyCraft roadmap · ඉදිරි සැලසුම්

This is a working plan. [GitHub Releases](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases) document shipped versions.

## Available today

- **Offline Sinhala & Singlish typing**: direct Sinhala phonetic layout, offline Singlish transliteration (`literal_singlish` default + optional live composing), next-word context prediction, and local personal dictionary.
- **Developer & productivity tools**: 5-row Termux coding layout (`latn_qwerty_us_termux`), split/one-handed/floating modes, scrollable 48dp quick-action toolbar, offline Emoji/Sticker/GIF pane, quick calculator, smart snippets, and volatile + AES-256-GCM encrypted pinned clipboard.
- **32 WCAG-checked themes**: includes 5 custom pattern keycap designs verified across 447 contrast pairs.
- **Accessibility & ergonomics**: O(1) TalkBack virtual keys with modifier state announcements, `fontScale` scaling, system haptic-feedback respect, and reduced-motion awareness.
- **Security & CI assurance**: hardened `Cdict` binary parser and HTTPS SHA-256 dictionary downloads, incognito/password input protection, JaCoCo unit coverage, Espresso device tests, CodeQL SAST, Trivy, and OpenSSF Scorecard.
- **Landing page & browser playground**: interactive browser demo with punctuation/line-break preservation, latest GitHub release version and APK download counter, QR download code, and bilingual EN/SI privacy page.

## Proposed next steps

- Submit the verified F-Droid metadata (`docs/fdroiddata/com.lakmal.keycraftsinhala.yml`) to upstream `fdroiddata`.
- Compare browser playground transliteration output against Android golden examples for vowels, conjuncts, and colloquial spellings.
- Expand Wijesekara and regional Sinhala vocabulary reviews in `srcs/dictionaries/si_reviewed.tsv`.
- Gather feedback from TalkBack and low-vision Sinhala users to refine spoken labels and high-contrast layouts.
- Track and resolve actionable OpenSSF Scorecard and CodeQL recommendations as issues.

## Suggest a change · යෝජනා

[Open an issue](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/issues/new/choose) with a short example, the current result, and the expected result. Use synthetic text and omit private messages. For security reports, follow [SECURITY.md](SECURITY.md).
