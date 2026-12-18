#!/bin/zsh
# Builds the release APK and signs it with your own key. apksigner asks for the password;
# nothing secret is written to disk.
#
#   scripts/release.sh path/to/your-key.jks
set -e
key=${1:?"Usage: scripts/release.sh path/to/your-key.jks"}
[ -f "$key" ] || { echo "No key at $key. See 'Release build' in the README." >&2; exit 1; }
key=${key:A}
cd "${0:A:h}/.."

: ${JAVA_HOME:="/Applications/Android Studio.app/Contents/jbr/Contents/Home"}
: ${ANDROID_HOME:="$HOME/Library/Android/sdk"}
export JAVA_HOME ANDROID_HOME PATH="$JAVA_HOME/bin:$PATH"

./gradlew :app:assembleRelease
version=$(sed -nE 's/.*versionName = "([^"]+)".*/\1/p' app/build.gradle.kts)
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
out="release/AIRPLAY-$version.apk"
mkdir -p release
"$tools/apksigner" sign --ks "$key" --out "$out" app/build/outputs/apk/release/app-release-unsigned.apk
"$tools/apksigner" verify "$out"
rm -f "$out.idsig"
echo "Signed: $out ($(du -h "$out" | cut -f1 | tr -d ' '))"
