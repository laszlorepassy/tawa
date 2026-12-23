#!/bin/sh
# Run inside the container: /src = repository (read-only), /out = result folder.
IMAGE="system-images;android-37.0;aosp_atd;x86_64"
SDK=/opt/android-sdk
TOOLS=$SDK/cmdline-tools/latest/bin
mkdir -p /work
cd /src
tar --exclude=./.git --exclude='*/build' --exclude=./.gradle --exclude=./out --exclude=./relay --exclude=./.tawa-signing -cf - . | tar -xf - -C /work
cd /work
sed -i 's/\r$//' gradlew
# Compiles first, so that the Kotlin compiler and the emulator are never in memory together.
sh gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest || exit 1

[ -d $SDK/emulator ] && [ -d $SDK/system-images/android-37.0/aosp_atd ] ||
  $TOOLS/sdkmanager emulator "$IMAGE" > /dev/null || exit 1
# A new device for every run, started without a snapshot: one of Android 17 comes back without its services.
export ANDROID_AVD_HOME=/tmp/avd
mkdir -p $ANDROID_AVD_HOME
echo no | $TOOLS/avdmanager create avd -n tawa -k "$IMAGE" -d pixel_6 > /dev/null || exit 1
$SDK/platform-tools/adb start-server
$SDK/emulator/emulator -avd tawa -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics \
  -gpu swiftshader_indirect -memory 2048 > /tmp/emulator.log 2>&1 &
waited=0
until [ "$($SDK/platform-tools/adb shell getprop sys.boot_completed 2> /dev/null)" = 1 ]; do
  waited=$((waited + 5))
  if [ $waited -gt 300 ]; then
    tail -30 /tmp/emulator.log
    echo "The emulator did not start."
    exit 1
  fi
  sleep 5
done

status=0
sh gradlew --no-daemon :app:connectedDebugAndroidTest "$@" || status=1
rm -rf /out/androidTest
mkdir -p /out/androidTest
cp -r app/build/reports/androidTests/connected/debug /out/androidTest/report
cp -r app/build/outputs/androidTest-results/connected/debug /out/androidTest/results
exit $status
