#!/bin/sh
# Run inside the container: /src = repository (read-only), /out = result folder, /signing = the release key.
set -e
mkdir -p /work
cd /src
tar --exclude=./.git --exclude='*/build' --exclude=./.gradle --exclude=./out --exclude=./relay --exclude=./.tawa-signing -cf - . | tar -xf - -C /work
cd /work
sed -i 's/\r$//' gradlew
status=0
sh gradlew --no-daemon $TAWA_GRADLE_FLAGS -PtawaVersionCode=$(($(date +%s) / 60)) "$@" || status=$?
cp app/build/outputs/apk/release/app-release.apk /out/tawa.apk 2>/dev/null || true
cp app/build/outputs/apk/debug/app-debug.apk /out/tawa-debug.apk 2>/dev/null || true
# The instrumented tests, for an emulator outside the container.
cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk /out/tawa-test.apk 2>/dev/null || true
# A new database version's exported schema belongs in shared/schemas; the unit test results are for reading.
rm -rf /out/schemas /out/unitTest
cp -r shared/schemas /out/schemas 2>/dev/null || true
mkdir -p /out/unitTest
cp app/build/test-results/testDebugUnitTest/*.xml domain/build/test-results/jvmTest/*.xml /out/unitTest/ 2>/dev/null || true
# The same tests run on both targets of the shared module, so their files have the same names.
for target in desktopTest testAndroidHostTest; do
  mkdir -p "/out/unitTest/$target"
  cp shared/build/test-results/$target/*.xml "/out/unitTest/$target/" 2>/dev/null || true
done
mkdir -p /out/unitTest/desktop
cp desktop/build/test-results/test/*.xml /out/unitTest/desktop/ 2>/dev/null || true
if [ -d desktop/build/screens ]; then
  rm -rf /out/desktopScreens
  cp -r desktop/build/screens /out/desktopScreens
fi
# The web app's site, only when this build made it (:web:siteWithServiceWorker).
if [ -d web/build/site ]; then
  rm -rf /out/web
  cp -r web/build/site /out/web
fi
exit $status
