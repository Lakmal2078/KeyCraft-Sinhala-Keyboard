# KeyCraft සිංහල යතුරුපුවරුව

[English](README.md) · [විස්තරාත්මක මාර්ගෝපදේශය](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/wiki) · [නිකුතු සටහන්](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest)

Android 10 සහ ඉන්පසු අනුවාද සඳහා නොමිලේ භාවිත කළ හැකි විවෘත මූලාශ්‍ර යතුරුපුවරුවකි. සිංහලෙන් කෙළින්ම ලියන්නත් Singlish වචනවලට සිංහල යෝජනා ලබාගන්නත් අන්තර්ජාලය අවශ්‍ය නැහැ.

**[APK එක ලබාගන්න](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest/download/KeyCraft-Sinhala-Keyboard-release.apk)** · [SHA-256 ගොනුව](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases/latest/download/KeyCraft-Sinhala-Keyboard-release.apk.sha256)

## පළමු වරට භාවිත කිරීම

1. APK එක සහ SHA-256 ගොනුව එකම නිකුතුවෙන් ලබාගෙන [ගොනුව සහ අත්සන පරීක්ෂා කරන්න](SECURITY.md#checking-a-download).
2. APK එක ස්ථාපනය කර KeyCraft විවෘත කරන්න. Android සැකසුම්වලින් KeyCraft සක්‍රිය කර ඔබේ යතුරුපුවරුව ලෙස තෝරන්න.
3. සටහනක් විවෘත කරන්න. සිංහල පිරිසැලැස්මේ **ක** ඔබා ඉන්පසු **ෙ** පිල්ලම යොදන්න. **කෙ** ලැබේ.
4. ඉංග්‍රීසි පිරිසැලැස්මේ **සි / EN** මගින් Singlish සක්‍රිය කරන්න. `aayuboovan` ලියා **ආයුබෝවන්** යෝජනාව තෝරන්න. පෙරනිමි සැකසුමේදී Space එබුවොත් ලියූ ඉංග්‍රීසි අකුරු එලෙසම පවතී.

## තේමා සහ රටා

![සිංහල යතුරු සහිත රටා පහේ පෙරදසුන](docs/assets/keycraft-patterns.png)

පද්ධතියේ තේමාව අනුගමනය කරන විකල්පයත් ඇතුළුව තේරීම් **32ක්** තිබේ. 1.4.9 අනුවාදයේ **Themes → රටා** යටතේ දුම්බර වියමන්, මී වදය, රූල් පොත, ඩෙනිම් මැහුම් සහ ග්‍රහලෝක කක්ෂ එක් කර ඇත.

යතුරු හැඩය **Theme** ලෙස තෝරා අභිරුචි වර්ණ අක්‍රිය කරන්න. මුල් හැඩය ලබාගැනීමට කොන්වල වක්‍රතාව 0% කරන්න. [රටා අත්හදා බලන්න](https://keycraft-sinhala-landing.lakmal-gamage.workers.dev/#themes).

## පෞද්ගලිකත්වය

පෞද්ගලික ශබ්දකෝෂය සහ ඉගෙනගත් වචන උපාංගයේ තබා ගනී. අමතර ශබ්දකෝෂ බාගැනීමට අන්තර්ජාලය භාවිත වේ. තෝරාගත් පෙළක් Translate මගින් යැවීමට පෙර අවසර ඉල්ලයි. අවසර දුන්නොත් එම පෙළ බ්‍රවුසරයේ ලිපිනයේ සහ ඉතිහාසයේ පෙනිය හැකියි.

## සංවර්ධනය හා දායකත්වය

JDK 17, Android SDK Platform 36, Build Tools 36.0.0 සහ Python 3 සකසා ව්‍යාපෘතියේ මුල් බහලුමෙන් පහත විධාන ධාවනය කරන්න.

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
python3 scripts/run_sinhala_python_tests.py
```

[දායකත්වය](CONTRIBUTING.md) · [ප්‍රජා රීති](CODE_OF_CONDUCT.md) · [ශබ්දකෝෂයට වචන එක් කිරීම](README.md#සිංහල-වචන-එක්-කිරීම) · [ආරක්ෂක ගැටලු](SECURITY.md)

Julow සහ දායකයන්ගේ [Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard) ඇසුරෙන් නිර්මාණය කර ඇත. [GPL-3.0 බලපත්‍රය](LICENSE) · [තෙවන පාර්ශ්ව සටහන්](docs/THIRD_PARTY_NOTICES.md)
