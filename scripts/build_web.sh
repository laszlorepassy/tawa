#!/bin/sh
# Builds the web app in Docker: out/web, the site to put on a web server (the page, the Kotlin/Wasm build, the icons,
# the service worker). It is not published by any script. Usage: sh scripts/build_web.sh
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

build_app :web:siteWithServiceWorker
echo "The site of the web app is in out/web."
