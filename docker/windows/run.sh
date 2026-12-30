#!/bin/sh
# Usage (Linux, as a user allowed to use Docker): sh docker/windows/run.sh app|installer VERSION [BUILD_TIME]
# `app` makes the folder out/windows/Tawa, `installer` packs it. build_windows.sh runs both.
set -e
cd "$(dirname "$0")/../.."
mkdir -p out/windows
docker build -q -t tawa-build docker > /dev/null
docker build -q -t tawa-windows docker/windows > /dev/null
docker run --rm -e TAWA_SOURCE -e TAWA_GRADLE_FLAGS -v "$PWD":/src:ro -v "$PWD/out/windows":/out -v tawa-gradle:/root/.gradle \
  tawa-windows sh -c 'sed "s/\r$//" "/src/docker/windows/$1.sh" > /tmp/b.sh && sh /tmp/b.sh "$2" "$3"' sh "$1" "$2" "$3"
