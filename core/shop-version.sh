#!/usr/bin/env bash
# Run from the repository root. The same source revision has the same public
# version on every platform, including rebuilds and stable promotions.
set -euo pipefail
file=core/shop-version.xcconfig
anchor=$(git log -1 --first-parent --format=%H HEAD -- "$file")
if [[ -z "$anchor" ]] || [[ "$(git rev-parse --is-shallow-repository)" == true ]]; then
  echo 'A complete checkout is required to calculate the release version.' >&2
  exit 1
fi
base=$(git show "HEAD:$file")
if [[ ! "$base" =~ ^MARKETING_VERSION[[:blank:]]*=[[:blank:]]*([0-9]+\.[0-9]+)\.([0-9]+)$ ]]; then
  echo 'Invalid MARKETING_VERSION in core/shop-version.xcconfig.' >&2
  exit 1
fi
line=${BASH_REMATCH[1]}
first=${BASH_REMATCH[2]}
distance=$(git rev-list --first-parent --count "$anchor..HEAD")
patch=$((10#$first + distance))
# Release 3.2.248 was withdrawn. Reserve that number after the 247 rollback.
if [[ $line == 3.2 && $first == 247 ]] && (( distance > 0 )); then
  patch=$((patch + 1))
fi
if (( patch > 65535 )); then
  echo 'Choose a new version line before exceeding the Windows installer limit.' >&2
  exit 1
fi
# Older Android installations compare the numeric text in the download feed.
# Keep that feed above the previously published 3.2.2412 while the signed APK
# and every platform show the same short version.
if [[ ${1:-} == --android-feed && $line == 3.2 ]]; then
  patch=$((10000 + patch))
fi
printf '%s.%d\n' "$line" "$patch"
