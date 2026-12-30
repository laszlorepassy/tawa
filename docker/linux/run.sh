#!/bin/sh
# Usage (Linux, as a user allowed to use Docker): sh docker/linux/run.sh VERSION [BUILD_TIME]
# Makes out/linux/Tawa.AppImage. build_linux.sh runs it.
set -e
cd "$(dirname "$0")/../.."
mkdir -p out/linux
docker build -q -t tawa-build docker > /dev/null
docker build -q -t tawa-linux docker/linux > /dev/null
docker run --rm -e TAWA_SOURCE -e TAWA_GRADLE_FLAGS -v "$PWD":/src:ro -v "$PWD/out/linux":/out -v tawa-gradle:/root/.gradle \
  tawa-linux sh -c 'sed "s/\r$//" /src/docker/linux/app.sh > /tmp/b.sh && sh /tmp/b.sh "$1" "$2"' sh "$1" "$2"
