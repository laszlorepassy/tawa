#!/bin/sh
# Builds the app in Docker. Extra arguments are Gradle tasks.
#
# Without them it makes all three apps: out/tawa.apk, the release signed with the key of make_release_key.sh
# (out/tawa-debug.apk while there is no key), out/windows/Tawa-setup.exe (see build_windows.sh) and
# out/linux/Tawa.AppImage (see build_linux.sh).
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

if [ $# -gt 0 ]; then
  build_app "$@"
  exit 0
fi
if has_key; then
  build_app :app:assembleRelease
else
  build_app :app:assembleDebug
fi
sh scripts/build_windows.sh
sh scripts/build_linux.sh
