#!/usr/bin/env bash
# Build a signed SeekerPulse APK with only the Android SDK command-line tools
# (no Gradle, no AndroidX — the app is pure Java against android.jar).
# Requires: JDK 17+ (JAVA_HOME) and Android SDK platform 34 + build-tools 34
# (ANDROID_HOME), e.g. installed via Android Studio or sdkmanager:
#   sdkmanager "platforms;android-34" "build-tools;34.0.0"
set -euo pipefail
cd "$(dirname "$0")"

: "${JAVA_HOME:?Set JAVA_HOME to a JDK 17+}"
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)"
PLATFORM="$(ls -d "$ANDROID_HOME"/platforms/android-*/ | sort -V | tail -1)"
ANDROID_JAR="${PLATFORM}android.jar"
echo "build-tools: $BT"
echo "platform:    $PLATFORM"

rm -rf build && mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir app/src/main/res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml build/res.zip \
  --java build/gen --min-sdk-version 26 --target-sdk-version 34
find app/src/main/java -name '*.java' > build/sources.txt
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 17 -target 17 -cp "$ANDROID_JAR" \
  -d build/classes @build/sources.txt
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')
cp build/unsigned.apk build/with-dex.apk
(cd build/dex && zip -q ../with-dex.apk classes.dex)
"$BT/zipalign" -f 4 build/with-dex.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore debug.keystore -storepass android \
    -keypass android -alias seekerpulse -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=SeekerPulse Debug,O=SeekerPulse,C=ID"
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --out seekerpulse.apk build/aligned.apk
"$BT/apksigner" verify --verbose seekerpulse.apk | head -3
ls -lh seekerpulse.apk
echo "Install on Seeker / any Android 8+ phone:  adb install -r seekerpulse.apk"
