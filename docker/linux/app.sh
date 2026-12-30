#!/bin/sh
# Run inside the container: /src = repository (read-only), /out = result folder, $1 = the version, $2 = the build time or empty.
set -e
mkdir -p /work
cd /src
tar --exclude=./.git --exclude='*/build' --exclude=./.gradle --exclude=./out --exclude=./relay --exclude=./.tawa-signing -cf - . | tar -xf - -C /work
cd /work
sed -i 's/\r$//' gradlew docker/linux/AppRun docker/linux/tawa.desktop
sh gradlew --no-daemon $TAWA_GRADLE_FLAGS :desktop:linuxFiles
app=desktop/build/linux
# The same Java modules as in the Windows app. Not compressed here: the whole AppImage is.
jlink --output $app/runtime \
  --add-modules java.desktop,java.logging,java.management,java.xml,jdk.unsupported,jdk.crypto.ec,jdk.accessibility,jdk.localedata \
  --include-locales=en,hu --strip-debug --no-header-files --no-man-pages
# The name of the program is what the system shows of it.
mv $app/runtime/bin/java $app/runtime/bin/tawa
# The licences of the locale data, whose module jlink leaves the legal folder out of.
mkdir /tmp/localedata
(cd /tmp/localedata && jmod extract "$JAVA_HOME/jmods/jdk.localedata.jmod")
rm -rf $app/runtime/legal/jdk.localedata
cp -r /tmp/localedata/legal $app/runtime/legal/jdk.localedata
cp docker/linux/AppRun docker/linux/tawa.desktop $app/
cp -r docker/linux/legal $app/legal
printf %s "$1" > $app/version
printf %s "$2" > $app/build-time
ln -s tawa.png $app/.DirIcon
chmod -R u=rwX,go=rX $app
chmod 755 $app/AppRun
# An AppImage is that program with a squashfs file system after it.
mksquashfs $app /tmp/app.squashfs -root-owned -noappend -no-progress -quiet -comp zstd -Xcompression-level 19
cat /opt/appimage-runtime /tmp/app.squashfs > /tmp/Tawa.AppImage
chmod 755 /tmp/Tawa.AppImage
cp /tmp/Tawa.AppImage /out/Tawa.AppImage
