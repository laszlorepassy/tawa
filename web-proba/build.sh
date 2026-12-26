#!/bin/sh
# Builds the trial page into out/web-proba. In WSL, as a user allowed to use Docker: sh web-proba/build.sh
# Then on the PC: python web-proba/serve.py
# The tawa-web-proba volume keeps the working folder, so that the next build only makes what changed.
set -e
cd "$(dirname "$0")/.."
mkdir -p out/web-proba
docker build -q -t tawa-build docker
docker build -q -t tawa-web-proba web-proba
docker run --rm -v "$PWD":/src:ro -v "$PWD/out/web-proba":/out -v tawa-gradle:/root/.gradle -v tawa-web-proba:/work \
  tawa-web-proba sh -ec '
  cd /work
  mkdir -p app/src/main/res/raw web-proba
  rm -rf web-proba/src web-proba/worker
  cp -r /src/gradle /src/gradlew .
  tar -C /src --exclude=build --exclude=.gradle --exclude=.kotlin --exclude=node_modules -cf - web-proba | tar -xf -
  cp /src/app/src/main/res/raw/gong.wav app/src/main/res/raw/
  sed -i "s/\r$//" gradlew
  sh gradlew --no-daemon --continue -p web-proba wasmJsBrowserDistribution
  rm -rf /out/*
  cp -r web-proba/build/dist/wasmJs/productionExecutable/. /out/'
