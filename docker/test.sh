#!/bin/sh
# Usage (Linux with KVM, as root): sh docker/test.sh [gradle arguments]
# Runs the instrumented tests on an Android 17 emulator.
# The tawa-sdk volume keeps the emulator and the system image.
set -e
cd "$(dirname "$0")/.."
mkdir -p out
docker build -q -t tawa-build docker
docker build -q -t tawa-test -f docker/test.Dockerfile docker
# The emulator talks to itself on ::1, so the container needs the IPv6 loopback address.
docker run --rm --init --name tawa-test --device /dev/kvm --shm-size 1g -e TAWA_SOURCE \
  --sysctl net.ipv6.conf.all.disable_ipv6=0 --sysctl net.ipv6.conf.lo.disable_ipv6=0 \
  -v "$PWD":/src:ro -v "$PWD/out":/out \
  -v tawa-gradle:/root/.gradle -v tawa-android:/root/.android \
  -v tawa-sdk:/opt/android-sdk \
  tawa-test sh -c 'sed "s/\r$//" /src/docker/test-inside.sh > /tmp/t.sh && sh /tmp/t.sh "$@"' sh "$@"
