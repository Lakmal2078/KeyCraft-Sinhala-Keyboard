# KeyCraft සිංහල යතුරුපුවරුව

[English README](README.md) · [වෙබ් අඩවිය](https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/) · [පෞද්ගලිකත්ව ප්‍රතිපත්තිය](docs/privacy.html) · [නිකුතු සටහන්](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest) · [ඉදිරි සැලසුම්](ROADMAP.md)

Android 10 (API 29) සහ ඉන්පසු අනුවාද සඳහා නොමිලේ භාවිත කළ හැකි, දැන්වීම් රහිත, විවෘත මූලාශ්‍ර (GPL-3.0) සිංහල යතුරුපුවරුවකි. සිංහල යතුරු වලින් කෙළින්ම ලියන්නත්, Singlish වචන සඳහා සිංහල යෝජනා ලබාගන්නත්, Termux coding පිරිසැලැස්ම භාවිත කරන්නත් අන්තර්ජාලය අවශ්‍ය නැත.

**[APK එක ලබාගන්න](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest/download/KeyCraft-Sinhala-Keyboard-release.apk)** · [SHA-256 ගොනුව](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest/download/KeyCraft-Sinhala-Keyboard-release.apk.sha256) · [අත්සන පරීක්ෂා කිරීම](SECURITY.md#checking-a-download)

## පළමු වරට ස්ථාපනය සහ භාවිතය

1. APK එක සහ SHA-256 ගොනුව එකම GitHub නිකුතුවෙන් බාගෙන `sha256sum -c KeyCraft-Sinhala-Keyboard-release.apk.sha256` මගින් ගොනුව තහවුරු කරන්න.
2. APK එක ස්ථාපනය කර KeyCraft විවෘත කරන්න. Android සැකසුම්වලින් KeyCraft සක්‍රිය කර ඔබේ යතුරුපුවරුව ලෙස තෝරන්න.
3. **සිංහල පිරිසැලැස්මේදී**: මුලින් ව්‍යඤ්ජනාක්ෂරය ඔබා ඉන්පසු පිල්ලම යොදන්න. උදාහරණයක් ලෙස **ක** ඔබා ඉන්පසු **ෙ** පිල්ලම යෙදූ විට **කෙ** ලැබේ. බැඳි අකුරු සඳහා හල් කිරිම (`්`) සමඟ ඊළඟ අකුර හෝ joiner යතුරු භාවිත කරන්න.
4. **Singlish ක්‍රමයේදී**: ඉංග්‍රීසි පිරිසැලැස්මේ **සි / EN** යතුරෙන් Singlish සක්‍රිය කරන්න. `aayuboovan` ලියා **ආයුබෝවන්** යෝජනාව තෝරන්න. පෙරනිමි සැකසුමේදී (**Keep literal Singlish** සක්‍රිය විට) Space එබුවොත් ලියූ ඉංග්‍රීසි අකුරු එලෙසම පවතී; සජීවී පරිවර්තනය සඳහා එම විකල්පය සැකසුම්වලින් අක්‍රිය කළ හැකිය.

| සිංහල යතුරුපුවරුව | Singlish යෝජනා | තේමා තේරීම | ශබ්දකෝෂ |
| --- | --- | --- | --- |
| ![සෘජු සිංහල යතුරුපුවරුව](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Singlish යෝජනා යතුරුපුවරුව](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![තේමා තේරීමේ පුවරුව](fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) | ![ශබ්දකෝෂ කළමනාකරණය](fastlane/metadata/android/en-US/images/phoneScreenshots/6.png) |

## ප්‍රධාන විශේෂාංග

- **සිංහල සහ Singlish ටයිප් කිරීම**: සෘජු සිංහල පිරිසැලැස්ම, offline Singlish පරිවර්තනය (`assets/dict/si.dict` + සමාලෝචිත Singlish වචන මාලාව), ඊළඟ වචන අනාවැකි, සහ උපාංගයේ සුරැකෙන පෞද්ගලික සිංහල ශබ්දකෝෂය (වචන 256 දක්වා).
- **Termux සහ ක්‍රමලේඛන පිරිසැලැස්ම**: පේළි 5ක Termux coding පිරිසැලැස්ම (`latn_qwerty_us_termux` - Esc, Tab, Ctrl, Alt, arrow සහ coding සංකේත සමඟ), corner swipes, custom XML පිරිසැලැසුම්, තනි-අතින් (one-handed) සහ floating ප්‍රකාර.
- **තේමා 32ක් සහ රටා 5ක්**: පද්ධති තේමාව, Monet, terminal තේමා (Dracula, Nord, Tokyo Night, Catppuccin, Gruvbox, Solarized), High Contrast, ශ්‍රී ලංකා තේමා සහ රටා 5ක් (WCAG වර්ණ වෙනස පරීක්ෂා කළ යුගල 447ක් සමඟ).
- **ඵලදායිතා මෙවලම්**: scroll කළ හැකි ක්ෂණික ක්‍රියා තීරුව, offline Emoji / Sticker / GIF පුවරුව, කර්සර සංස්කරණ පුවරුව, ක්ෂණික ගණක යන්ත්‍රය (`(2+3)*4` -> `= 20`), smart snippets සහ clipboard කළමනාකරණය.
- **ප්‍රවේශ්‍යතාව (Accessibility)**: TalkBack virtual යතුරු සහ modifier තත්ත්ව ප්‍රකාශන, 48dp අවම ස්පර්ශ ප්‍රමාණ, `fontScale` අනුකූල අකුරු ප්‍රමාණය, Android පද්ධති haptics අනුගමනය, සහ reduced-motion සහාය.

## තේමා සහ රටා

![සිංහල යතුරු සහිත රටා පහේ පෙරදසුන](docs/assets/keycraft-patterns.png)

**සැකසුම් -> තේමාව** යටතේ තේමා **32ක්** තිබේ. **රටා (Patterns)** යටතේ දුම්බර වියමන් (Dumbara Weave), මී වදය (Honeycomb), රූල් පොත (School Notebook), ඩෙනිම් මැහුම් (Denim Stitch) සහ ග්‍රහලෝක කක්ෂ (Planet Orbit) තෝරාගත හැකිය.

රටා පූර්ණ ලෙස පෙනීමට **යතුරු හැඩය** **Theme** ලෙස තෝරා, අභිරුචි වර්ණ අක්‍රිය කර, කොන් වක්‍රතාව `0%` ලෙස තබන්න. [වෙබ් අඩවියේ රටා අත්හදා බලන්න](https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/#themes).

## පෞද්ගලිකත්වය සහ ආරක්ෂාව

සම්පූර්ණ විස්තර සඳහා ද්විභාෂා [පෞද්ගලිකත්ව පිටුව](docs/privacy.html) සහ [SECURITY.md](SECURITY.md) බලන්න.

- **උපාංගය තුළම ටයිප් කිරීම**: සිංහල පරිවර්තනය, යෝජනා, පෞද්ගලික ශබ්දකෝෂය සහ ඉගෙනගත් වචන උපාංගයේ Credential-Encrypted ගබඩාවේ පමණක් තබා ගනී. Android cloud backup සහ device-to-device transfer අක්‍රිය කර ඇත (`allowBackup="false"`).
- **රහස්‍ය ක්ෂේත්‍ර ආරක්ෂාව**: මුරපද (password) සහ incognito (`IME_FLAG_NO_PERSONALIZED_LEARNING`) ක්ෂේත්‍රවලදී යෝජනා, ඉගෙනීම, වචන මැකීමේදී පෙළ කියවීම, Translate, සහ මෑත emoji සුරැකීම ස්වයංක්‍රීයව අක්‍රිය වේ.
- **Clipboard ආරක්ෂාව**: තාවකාලික clipboard ඉතිහාසය memory හි පමණක් (උපරිම පැය 24 TTL) රැඳෙන අතර, අංක 4-8 OTP කේත පෙරා හරී. ඉතිහාසය මැකූ විට හෝ කල් ඉකුත් වූ විට රූප thumbnails cache එකෙන් ඉවත් කරයි. Pin කළ entries AndroidKeyStore AES-256-GCM මගින් සංකේතනය කරයි (උපරිම අයිතම 50 / අකුරු 4,096).
- **අමතර ශබ්දකෝෂ බාගැනීම**: අන්තර්ජාල අවසරය (`INTERNET`) භාවිත වන්නේ ඔබ ඉල්ලන අමතර ශබ්දකෝෂ සඳහා පමණි. HTTPS, SHA-256 සත්‍යාපනය (වෙනස් කළ ගොනු ප්‍රතික්ෂේප කිරීම), 32 MB සීමාව සහ atomic ලිවීම ක්‍රියාත්මක වේ.
- **Translate කෙටිමඟ**: රහස්‍ය ක්ෂේත්‍රවල අක්‍රිය වන අතර, තෝරාගත් පෙළ (උපරිම අකුරු 2,000) Google Translate වෙත යැවීමට පෙර අවසර ඉල්ලයි.

## සිංහල වචන එක් කිරීම

නව වචනයක් එක් කිරීමට [`srcs/dictionaries/si_reviewed.tsv`](srcs/dictionaries/si_reviewed.tsv) වෙත UTF-8 TSV පේළියක් යොදන්න. තීරු පිළිවෙළ: `word`, `priority` (1-15, හිස් නම් 12), `singlish_aliases` (comma වලින් වෙන් කළ lowercase ASCII aliases), `source` (`https://` හෝ `repo:`), `license` (SPDX identifier), `review` යොමුව සහ `status` (`PENDING`, `APPROVED` හෝ `REJECTED`).

- `word` තීරුවට එක් සිංහල වචනයක් යොදන්න. Generator එක NFC වලට normalize කර සමාන වචන, වැරදි අක්ෂර සහ අසම්පූර්ණ පිල්ලම් හෝ joiner අනුක්‍රම ප්‍රතික්ෂේප කරයි.
- ශබ්දකෝෂයට සහ alias ගොනුවට එක් වන්නේ `APPROVED` පේළි පමණි.
- වෙනස්කම් කළ පසු පහත විධාන ධාවනය කර සත්‍යාපනය කරන්න:

```sh
python3 gen_sinhala_dict.py
python3 gen_sinhala_dict.py --check
python3 scripts/run_sinhala_python_tests.py
./gradlew testDebugUnitTest
```

වැඩි විස්තර සඳහා [ශබ්දකෝෂ මූලාශ්‍ර සහ බලපත්‍ර](srcs/dictionaries/README.md) සහ [වාක්‍ය 100ක Top-3 benchmark එක](docs/SINHALA_TOP3_BENCHMARK.md) බලන්න.

## ගැටලු නිරාකරණය (Troubleshooting)

- **සිංහල යෝජනා නොපෙනේ නම්**: සැකසුම්වල **Sinhala transliteration** සක්‍රිය දැයි බලන්න, ඉංග්‍රීසි පිරිසැලැස්මේ **සි / EN** සිංහලට මාරු කරන්න. මුරපද සහ incognito ක්ෂේත්‍රවල යෝජනා හිතාමතාම සඟවා ඇත.
- **Space එබූ විට Singlish පරිවර්තනය නොවේ නම්**: ඉංග්‍රීසි වචන ආරක්ෂා කිරීමට **Keep literal Singlish** පෙරනිමියෙන් සක්‍රියයි. යෝජනාව touch කරන්න, නැතහොත් Space-to-convert සඳහා එය සැකසුම්වලින් අක්‍රිය කරන්න.
- **යතුරු කම්පනය (Vibration) නැවතී ඇත්නම්**: Custom vibration අක්‍රිය විට Android පද්ධති touch feedback සැකසුම අනුගමනය කරයි.

## සංවර්ධනය හා දායකත්වය

JDK 17, Android SDK Platform 36, Build Tools 36.0.0 සහ Python 3.11+ සකසා පහත විධාන ධාවනය කරන්න:

```sh
./gradlew assembleDebug
./gradlew test jacocoTestReport lintDebug
python3 check_layout.py
python3 check_theme_contrast.py
python3 scripts/run_sinhala_python_tests.py
node --test scripts/test-website.mjs
```

[දායකත්ව මාර්ගෝපදේශය](CONTRIBUTING.md) · [පද්ධති ආකෘතිය](docs/ARCHITECTURE.md) · [සිංහල එන්ජින් ආකෘතිය](docs/SINHALA_ARCHITECTURE.md) · [පරීක්ෂණ සහ CI](docs/TESTING_AND_CI.md) · [ප්‍රජා රීති](CODE_OF_CONDUCT.md) · [ආරක්ෂක ගැටලු](SECURITY.md)

Julow සහ දායකයන්ගේ [Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard) ඇසුරෙන් නිර්මාණය කර ඇත. [GPL-3.0 බලපත්‍රය](LICENSE) · [තෙවන පාර්ශ්ව සටහන්](docs/THIRD_PARTY_NOTICES.md)
