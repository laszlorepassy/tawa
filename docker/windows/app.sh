#!/bin/sh
# Run inside the container: /src = repository (read-only), /out = result folder, $1 = the version, $2 = the build time or empty.
set -e
mkdir -p /work
cd /src
tar --exclude=./.git --exclude='*/build' --exclude=./.gradle --exclude=./out --exclude=./relay --exclude=./.tawa-signing -cf - . | tar -xf - -C /work
cd /work
sed -i 's/\r$//' gradlew
sh gradlew --no-daemon $TAWA_GRADLE_FLAGS :desktop:windowsFiles
app=desktop/build/windows
# The Java modules the app uses, for Windows; java.naming and the like are not among them. TLS needs jdk.crypto.ec.
jlink --module-path /opt/windows-jdk/jmods --output $app/runtime \
  --add-modules java.desktop,java.logging,java.management,java.xml,jdk.unsupported,jdk.crypto.ec,jdk.accessibility,jdk.localedata \
  --include-locales=en,hu --strip-debug --no-header-files --no-man-pages --compress=zip-6
# jpackage makes no Windows app on Linux, but the exe it would use is in its module.
mkdir /tmp/jpackage
(cd /tmp/jpackage && jmod extract /opt/windows-jdk/jmods/jdk.jpackage.jmod)
cp /tmp/jpackage/classes/jdk/jpackage/internal/resources/jpackageapplauncherw.exe $app/Tawa.exe
# The licences of the exe, and of the locale data, whose module jlink leaves the legal folder out of.
cp -r /tmp/jpackage/legal $app/runtime/legal/jdk.jpackage
mkdir /tmp/localedata
(cd /tmp/localedata && jmod extract /opt/windows-jdk/jmods/jdk.localedata.jmod)
rm -rf $app/runtime/legal/jdk.localedata
cp -r /tmp/localedata/legal $app/runtime/legal/jdk.localedata
{
  echo "[Application]"
  echo "app.mainclass=hu.repassylaszlo.tawa.desktop.MainKt"
  (cd $app/app && for jar in *.jar; do printf 'app.classpath=$APPDIR\\%s\n' "$jar"; done)
  echo
  echo "[JavaOptions]"
  echo "java-options=-Djpackage.app-version=$1"
  echo "java-options=-Dtawa.build-time=$2"
  # It waits in the tray all day, so it should be small.
  echo "java-options=-XX:+UseSerialGC"
  echo "java-options=-Xms16m"
  echo "java-options=-Xmx384m"
  echo "java-options=-XX:MinHeapFreeRatio=10"
  echo "java-options=-XX:MaxHeapFreeRatio=30"
} > $app/app/Tawa.cfg
rm -rf /out/Tawa
cp -r $app /out/Tawa
