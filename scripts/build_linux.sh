#!/bin/sh
# Builds the Linux app in Docker: out/linux/Tawa.AppImage, one file that runs on any desktop Linux of today
# (64-bit Intel or AMD). Usage: sh scripts/build_linux.sh [VERSION [BUILD_TIME]]; only publish.sh gives a build time.
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

sh docker/linux/run.sh "${1:-$(date +%Y-%m-%d)}" "${2:-}"
show_made out/linux/Tawa.AppImage
