#!/usr/bin/env bash
# CI only. Never expose a partial download to Gradle or trust a cache hit blindly.
set -euo pipefail
cd "$(dirname "$0")/.."
dir=.gradle/verified-robolectric
mkdir -p "$dir"
tmp=$(mktemp "$dir/.download.XXXXXX")
trap 'rm -f "$tmp"' EXIT
while read -r digest jar; do
  jar=${jar%$'\r'}
  version=${jar#android-all-instrumented-}
  path=org/robolectric/android-all-instrumented/${version%.jar}/$jar
  if echo "$digest  $dir/$jar" | sha256sum --check --status 2>/dev/null; then
    echo "Verified cached $jar"
    continue
  fi
  for base in https://repo.maven.apache.org/maven2 https://maven-central.storage-download.googleapis.com/maven2; do
    echo "Fetching $jar from $base"
    if curl --fail --silent --show-error --location --proto '=https' \
        --connect-timeout 15 --max-time 180 --retry 2 --retry-max-time 100 \
        --output "$tmp" "$base/$path" </dev/null &&
        echo "$digest  $tmp" | sha256sum --check --status; then
      mv -f "$tmp" "$dir/$jar"
      continue 2
    fi
    echo "Could not fetch and verify $jar from $base" >&2
  done
  echo "No verified copy of $jar available" >&2
  exit 1
done < tools/robolectric.sha256
