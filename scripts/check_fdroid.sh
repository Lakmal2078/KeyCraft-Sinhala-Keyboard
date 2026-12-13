#!/usr/bin/env bash
# Use a fresh, isolated F-Droid checkout and a checksum-verified Gradle distribution.
set -euo pipefail
app=com.lakmal.keycraftsinhala
root=$(git rev-parse --show-toplevel)
work=$(mktemp -d)
echo "Working directory: $work"
cd "$work"
mkdir metadata
cp "$root/docs/fdroiddata/$app.yml" metadata/
version=$(awk '/^CurrentVersionCode:/ {print $2}' "metadata/$app.yml")
gradle=9.6.0
digest=bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01
curl -fsSL --retry 3 "https://services.gradle.org/distributions/gradle-$gradle-bin.zip" -o gradle.zip
echo "$digest  gradle.zip" | sha256sum -c -
unzip -q gradle.zip
printf 'gradle: "%s/gradle-%s/bin/gradle"\nsdk_path: "%s"\n' "$work" "$gradle" "${ANDROID_HOME:?Android SDK required}" >config.yml
fdroid lint "$app"
fdroid scanner "$app:$version"
fdroid build --test "$app:$version"
apk="tmp/${app}_$version.apk"
test -s "$apk"
"$ANDROID_HOME/build-tools/36.0.0/aapt" dump badging "$apk" > badging.txt
head -n 3 badging.txt
grep -F "name='$app' versionCode='$version' versionName='$(awk '/^CurrentVersion:/ {print $2}' metadata/"$app.yml")'" badging.txt
