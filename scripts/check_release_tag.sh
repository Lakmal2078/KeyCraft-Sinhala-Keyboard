#!/usr/bin/env bash
# Compare the packaged manifest with the Git tag before signing.
set -euo pipefail
tag=${1:?Expected release tag}
apk=${2:?Expected APK path}
badging=$("${AAPT:-aapt}" dump badging "$apk")
version=$(sed -n "s/^package: .* versionName='\\([^']*\\)'.*/\\1/p" <<< "$badging")
if [[ -z "$version" || "$tag" != "v$version" ]]; then
  echo "Tag $tag does not match APK versionName '$version'. Check build.gradle.kts." >&2
  exit 1
fi
echo "APK matches $tag"
