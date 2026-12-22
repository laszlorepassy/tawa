#!/bin/sh
# Run inside the container: /src = repository (read-only), /out = result folder, /signing = the release key.
set -e
mkdir -p /work
cd /src
tar --exclude=./.git --exclude='*/build' --exclude=./.gradle --exclude=./out --exclude=./.tawa-signing -cf - . | tar -xf - -C /work
cd /work
sed -i 's/\r$//' gradlew
status=0
sh gradlew --no-daemon -PtawaVersionCode=$(($(date +%s) / 60)) "$@" || status=$?
cp app/build/outputs/apk/release/app-release.apk /out/tawa.apk 2>/dev/null || true
cp app/build/outputs/apk/debug/app-debug.apk /out/tawa-debug.apk 2>/dev/null || true
# A new database version's exported schema belongs in app/schemas; the unit test results are for reading.
rm -rf /out/schemas /out/unitTest
cp -r app/schemas /out/schemas 2>/dev/null || true
mkdir -p /out/unitTest
cp app/build/test-results/testDebugUnitTest/*.xml domain/build/test-results/test/*.xml /out/unitTest/ 2>/dev/null || true
exit $status
