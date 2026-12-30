#!/bin/sh
# Usage (Linux, as a user allowed to use Docker): sh docker/run.sh [gradle tasks]
# TAWA_SIGNING is the folder of the release key, if there is one. TAWA_SOURCE is what scripts/lib.sh says.
# The volumes keep the Gradle cache and the debug signing key between builds.
set -e
cd "$(dirname "$0")/.."
mkdir -p out
docker build -q -t tawa-build docker
[ $# -gt 0 ] || set -- :app:assembleDebug
docker run --rm -e TAWA_SOURCE -e TAWA_GRADLE_FLAGS -v "$PWD":/src:ro -v "$PWD/out":/out \
  ${TAWA_SIGNING:+-v "$TAWA_SIGNING":/signing:ro -e TAWA_SIGNING=/signing} \
  -v tawa-gradle:/root/.gradle -v tawa-android:/root/.android \
  tawa-build sh -c 'sed "s/\r$//" /src/docker/build.sh > /tmp/b.sh && sh /tmp/b.sh "$@"' sh "$@"
