# Android lint review for KeyCraft 1.4.7

[Row-by-row decisions for all 364 entries](lint-review-1.4.7.csv) · [Verification run](https://github.com/Lakmal2078/KeyCraft-Sinhala-Keyboard/actions/runs/49148880574)

The debug scan used the 1.4.7 app source, Android Gradle Plugin 9.5.3 and the existing lint severity configuration. The runner removed the baseline setting only in its disposable checkout. It reported 681 warnings and zero errors. Of those warnings, 337 correspond to legacy entries and 344 fall outside the old list. The 344 may include findings from newer tooling or changes made since the original baseline.

| Rule | Original | Still reported | Retired | Full scan |
| --- | ---: | ---: | ---: | ---: |
| MissingTranslation | 285 | 285 | 0 | 487 |
| UnusedResources | 42 | 38 | 4 | 65 |
| SetTextI18n | 9 | 0 | 9 | 0 |
| HardcodedText | 7 | 0 | 7 | 0 |
| GradleDependency | 5 | 5 | 0 | 6 |
| Typos | 3 | 3 | 0 | 3 |
| ObsoleteSdkInt | 3 | 3 | 0 | 91 |
| UseCompoundDrawables | 3 | 0 | 3 | 0 |
| Overdraw | 2 | 1 | 1 | 3 |
| AndroidGradlePluginVersion | 1 | 0 | 1 | 0 |
| NewerVersionAvailable | 1 | 0 | 1 | 0 |
| DrawAllocation | 1 | 1 | 0 | 1 |
| MonochromeLauncherIcon | 1 | 0 | 1 | 0 |
| RtlHardcoded | 1 | 1 | 0 | 1 |
| Other rules | 0 | 0 | 0 | 24 |
| **Total** | **364** | **337** | **27** | **681** |

The other 24 warnings comprise ButtonStyle (15), IconLauncherShape (5), NotShrinkingResources (2), OldTargetApi (1) and TextConcatSpace (1).

## How to interpret the review

Findings were paired once by rule, source path and stable identifiers such as string key, resource name, dependency coordinate or SDK conditional. Layout and drawing findings used rule and file where unique. Updated messages, shifted line numbers and changed locale lists were allowed. Android lint may use a different matching algorithm. A retired row means this run did not reproduce the warning. No app resources were deleted or additional warnings suppressed.

## Recommended work order

1. Review locale gaps in setup and privacy text first. None of the 487 missing-translation messages listed Sinhala. This does not establish translation quality.
2. Remove obsolete API branches in small changes with device tests. Start with the pre-21 navigation bar guard and the duplicate right margin in the color preview. Preserve checks for API levels above the minimum of 29.
3. Verify resource usage in both variants before removing anything. Gradle supplies app names via resValue. Check theme lookups and generated resources separately.
4. Profile Keyboard2View before changing the allocation inside layout. Verify the clipboard, emoji and editing surfaces in light and dark themes before changing backgrounds.
5. Review SDK and library upgrades individually. Keep release resource shrinking enabled. The two shrinking warnings concern debug configuration.
