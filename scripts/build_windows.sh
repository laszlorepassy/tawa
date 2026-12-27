#!/bin/sh
# Builds the Windows app in Docker, on Windows or Linux.
# Makes out/windows/Tawa, a folder that runs from anywhere (Tawa.exe), and out/windows/Tawa-setup.exe, its installer.
# Usage: sh scripts/build_windows.sh [VERSION [BUILD_TIME]]; only publish.sh gives a build time.
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

version=${1:-$(date +%Y-%m-%d)}
build_time=${2:-}
sh docker/windows/run.sh app "$version" "$build_time"
# Has to be done before the exe is packed. Java's icon and version info are replaced: see tools/.../tools/Pe.kt.
OUT_DIR=out/windows sh scripts/tool.sh exe /out/Tawa/Tawa.exe /out/Tawa/tawa.ico "$version"
sh docker/windows/run.sh installer "$version"
show_made out/windows/Tawa/Tawa.exe
show_made out/windows/Tawa-setup.exe
