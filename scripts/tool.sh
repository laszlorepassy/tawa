#!/bin/sh
# Runs the program of the tools folder (the Kotlin tools that replaced the Python scripts) in the build container.
# Usage: sh scripts/tool.sh chime /out           (or: sh scripts/tool.sh exe /out/Tawa/Tawa.exe /out/Tawa/tawa.ico 2026-12-25)
# The folder OUT_DIR of the PC (default out/tool) is /out in the container, so the arguments name paths in it as /out/...
# Run by the scripts, in the tawa-dev container with the same paths, or in WSL by a user allowed to use Docker.
set -e
cd "$(dirname "$0")/.."
out=${OUT_DIR:-out/tool}
mkdir -p "$out"
docker build -q -t tawa-build docker > /dev/null
docker run --rm -e TAWA_GRADLE_FLAGS -v "$PWD":/src:ro -v "$PWD/$out":/out -v tawa-gradle:/root/.gradle tawa-build \
  sh -c 'mkdir -p /work && cd /src && tar --exclude=./.git --exclude="*/build" --exclude=./.gradle --exclude=./out --exclude=./relay --exclude=./.tawa-signing -cf - . | tar -xf - -C /work && cd /work && sed -i "s/\r$//" gradlew && sh gradlew --no-daemon $TAWA_GRADLE_FLAGS -q :tools:run --args="$*"' sh "$@"
