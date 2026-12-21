#!/usr/bin/env bash
# Builds launcher/build/dumbtv-home.apk from the bare SDK tools: no Gradle, no libraries.
# Needs a JDK 17+ and an Android SDK with platforms;android-$MIN_SDK and any build-tools.
#   MIN_SDK=25 (default)  one APK for Fire OS 6, 7 and 8: the published release. Compiling
#                         against android-25 makes javac reject any android.* API Fire OS 6
#                         lacks; java.* calls are checked against JDK 8 by --release 8, so keep
#                         them to what Android 7.1 has. Fire OS 7/8 see one permission,
#                         RECEIVE_BOOT_COMPLETED (Filter); the Keeper's other two are capped
#                         at maxSdkVersion 27.
#   MIN_SDK=28            Android 9+ only, as releases up to 1.1 were
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

# shellcheck disable=SC1091
source version.env
MIN_SDK=${MIN_SDK:-25}

SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z $SDK ]]; then
  for d in /opt/homebrew/share/android-commandlinetools "$HOME/Library/Android/sdk"; do
    if [[ -f $d/platforms/android-$MIN_SDK/android.jar ]]; then SDK=$d; break; fi
  done
fi
JAR=$SDK/platforms/android-$MIN_SDK/android.jar
BT=$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -V | tail -1 || true)
[[ -f $JAR ]] || { echo "error: $JAR missing — sdkmanager 'platforms;android-$MIN_SDK'" >&2; exit 1; }
[[ -x $BT/aapt2 ]] || { echo "error: no build-tools in $SDK — sdkmanager 'build-tools;34.0.0'" >&2; exit 1; }
# Windows build-tools ship d8 and apksigner as .bat files only.
D8=$BT/d8; [[ -e $D8 ]] || D8=$BT/d8.bat
APKSIGNER=$BT/apksigner; [[ -e $APKSIGNER ]] || APKSIGNER=$BT/apksigner.bat

JDK17_PATHS=(/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home /usr/lib/jvm/java-17-openjdk)
javac_major() { "$1/bin/javac" -version 2>&1 | sed -n 's/^javac \([0-9]*\).*/\1/p'; }

if [[ -z ${JAVA_HOME:-} || ! -x ${JAVA_HOME:-}/bin/javac ]]; then
  for j in "${JDK17_PATHS[@]}" /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home \
           "$(/usr/libexec/java_home 2>/dev/null || true)"; do
    if [[ -n $j && -x $j/bin/javac ]]; then JAVA_HOME=$j; break; fi
  done
fi
# build-tools 34's bundled d8 threw an internal NullPointerException dexing an anonymous inner
# class (Keeper$1) compiled by JDK 27, even with --release 8. JDK 17 builds it cleanly. Only 27
# was seen failing; 21 is a conservative cut-off, since macOS's java_home and a Linux distro's
# default javac both commonly land on something newer than 17 now.
if [[ -z ${JAVA_HOME:-} ]] || [[ $(javac_major "$JAVA_HOME") -ge 21 ]]; then
  for j in "${JDK17_PATHS[@]}"; do [[ -x $j/bin/javac ]] && { JAVA_HOME=$j; break; }; done
fi
[[ -x ${JAVA_HOME:-}/bin/javac ]] || {
  echo "error: no JDK found — brew install openjdk@17 (macOS) or pacman -S jdk17-openjdk (Arch)" >&2
  exit 1
}
if [[ $(javac_major "$JAVA_HOME") -ge 21 ]]; then
  echo "warning: $JAVA_HOME is JDK $(javac_major "$JAVA_HOME"); build-tools' d8 crashed on JDK 27 output — install a JDK 17 if this fails" >&2
fi
export JAVA_HOME

KEYSTORE=${DUMBTV_KEYSTORE:-$PWD/release.keystore}
KEYPASS=${DUMBTV_KEYPASS:-dumbtvhome}
if [[ ! -f $KEYSTORE ]]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" -alias home -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$KEYPASS" -keypass "$KEYPASS" -dname "CN=dumbtv home" >/dev/null
  echo "created signing key $KEYSTORE (keep it: updates must be signed with the same key)"
fi

WORK=$(mktemp -d "${TMPDIR:-/tmp}/dumbtv-home.XXXXXX")
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/gen" "$WORK/classes" build

BUILD_BRANCH=unknown
BUILD_COMMIT=unknown
BUILD_STATE=unknown
if command -v git >/dev/null 2>&1 && git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  BUILD_BRANCH=$(git symbolic-ref --quiet --short HEAD || printf 'detached HEAD')
  BUILD_COMMIT=$(git rev-parse --short=12 HEAD)
  BUILD_STATE=clean
  if [[ -n $(git status --porcelain --untracked-files=normal) ]]; then BUILD_STATE=dirty; fi
fi
BUILD_EPOCH=$(date -u '+%s')
BUILD_DATE=$(date -u '+%Y-%m-%d %H:%M:%S UTC')
printf -v BUILD_TEXT 'Build information\nVersion: %s (%s)\nBranch: %s\nCommit: %s\nWorking tree: %s\nBuilt: %s\nMinimum SDK: %s' \
  "$VERSION_NAME" "$VERSION_CODE" "$BUILD_BRANCH" "$BUILD_COMMIT" "$BUILD_STATE" "$BUILD_DATE" "$MIN_SDK"
BUILD_TEXT=${BUILD_TEXT//\\/\\\\}
BUILD_TEXT=${BUILD_TEXT//\"/\\\"}
BUILD_TEXT=${BUILD_TEXT//$'\n'/\\n}
mkdir -p "$WORK/gen/tv/dumbtv/home"
printf 'package tv.dumbtv.home;\nfinal class BuildInfo {\n    static final String TEXT = "%s";\n    static final long BUILT_AT = %s000L;\n}\n' \
  "$BUILD_TEXT" "$BUILD_EPOCH" > "$WORK/gen/tv/dumbtv/home/BuildInfo.java"

"$BT/aapt2" compile --dir res -o "$WORK/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml "$WORK/res.zip" \
  --min-sdk-version "$MIN_SDK" --target-sdk-version 28 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --java "$WORK/gen" -o "$WORK/app.apk"

find src "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
"$JAVA_HOME/bin/javac" --release 8 -Xlint:all -Xlint:-options -Werror -encoding UTF-8 \
  -classpath "$JAR" -d "$WORK/classes" @"$WORK/sources.txt"

find "$WORK/classes" -name '*.class' > "$WORK/classes.txt"
"$D8" --release --min-api "$MIN_SDK" --lib "$JAR" --output "$WORK" @"$WORK/classes.txt"
if command -v zip >/dev/null; then (cd "$WORK" && zip -q -X app.apk classes.dex)
else (cd "$WORK" && python -I -c "import zipfile; zipfile.ZipFile('app.apk', 'a', zipfile.ZIP_DEFLATED).write('classes.dex')")
fi

"$BT/zipalign" -f -p 4 "$WORK/app.apk" "$WORK/aligned.apk"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass "pass:$KEYPASS" --key-pass "pass:$KEYPASS" \
  --out build/dumbtv-home.apk "$WORK/aligned.apk"
"$APKSIGNER" verify build/dumbtv-home.apk

perms=$("$BT/aapt2" dump permissions build/dumbtv-home.apk | grep -c 'uses-permission' || true)
printf 'built build/dumbtv-home.apk  %s bytes  %s uses-permission entries\n' \
  "$(wc -c < build/dumbtv-home.apk | tr -d ' ')" "$perms"
