#!/bin/sh
# Builds, tests and publishes the app. Needs only Docker, and gh for publishing. On Windows dev.cmd starts it, in the sh of Git.
set -e
cd "$(dirname "$0")"

usage() {
  cat <<'TEXT'
Usage: ./dev.sh COMMAND [ARGUMENTS]     on Windows: .\dev COMMAND [ARGUMENTS]

build                 all three apps, into the out folder
build GRADLE-TASKS    these tasks, for example :desktop:test
windows               the Windows app and its installer
linux                 the Linux app
web                   the web app's site, into the out/web folder (not published)
test                 the tests on an Android emulator; --quick: the main ones, --screens: only screenshots
publish [DATE]        pushes, builds and publishes everything; --dry-run: only checks and shows what it would do
key                   makes the key that signs the releases
chime                 calculates the sounds
TEXT
}

case $1 in
  build | windows | linux | web | test | publish | key | chime) ;;
  "" | help | -h | --help) usage; exit ;;
  *) usage >&2; exit 2 ;;
esac

# In the sh of Git on Windows the paths given to Docker must stay as written here: Docker Desktop takes a folder of the
# PC as /c/..., also from a container.
windows=
case $(uname -s) in
  MINGW* | MSYS*)
    windows=1
    export MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*'
    ;;
esac
host_path() {
  if [ -n "$windows" ]; then
    cygpath -m "$1" | sed 's|^\([A-Za-z]\):|/\L\1|'
  else
    printf '%s\n' "$1"
  fi
}
project=$(host_path "$PWD")

TAWA_SIGNING=${TAWA_SIGNING:-$HOME/.tawa-signing}
mode=:ro
if [ "$1" = key ]; then
  mkdir -p -m 700 "$TAWA_SIGNING"
  mode=
fi
if [ -d "$TAWA_SIGNING" ]; then
  TAWA_SIGNING=$(host_path "$(cd "$TAWA_SIGNING" && pwd)")
else
  TAWA_SIGNING=
fi
export TAWA_SIGNING

# The working copy has the line ends of the Git of the PC: with another setting every file would look changed.
[ -n "$TAWA_AUTOCRLF" ] || TAWA_AUTOCRLF=$(git config core.autocrlf 2> /dev/null || echo false)

socket=${DOCKER_HOST:-unix:///var/run/docker.sock}
case $socket in
  unix://*) socket=${socket#unix://} ;;
  *) echo "Docker has to run on this PC, not at $socket." >&2; exit 1 ;;
esac

# In a rootless Docker the root of the container is the user already. On Windows the files have no such owner.
TAWA_OWNER=
if [ -z "$windows" ] && [ "$(id -u)" != 0 ] && ! docker info -f '{{.SecurityOptions}}' | grep -q rootless; then
  TAWA_OWNER=$(id -u):$(id -g)
fi
export TAWA_OWNER

# Docker is not up yet right after it has been started: wait for it.
command -v docker > /dev/null || { echo "Docker is needed, and is not installed." >&2; exit 1; }
tries=60
until docker info > /dev/null 2>&1; do
  tries=$((tries - 1))
  if [ "$tries" -eq 0 ]; then
    echo "Docker does not answer: $(docker info 2>&1 | grep -i error | head -n 1)" >&2
    exit 1
  fi
  if [ "$tries" -eq 59 ]; then echo "Waiting for Docker..." >&2; fi
  sleep 2
done

docker build -q -t tawa-dev docker/dev > /dev/null

# The folders have the same path inside: the containers that the scripts start get them from the Docker of the PC.
container() {
  terminal=
  if [ -t 0 ] && [ -t 1 ]; then terminal=-t; fi
  gitconfig=
  if [ "$1" = publish ]; then gitconfig=${TAWA_GITCONFIG:-$HOME/.gitconfig}; fi
  [ -f "$gitconfig" ] || gitconfig=
  if [ -n "$gitconfig" ]; then gitconfig=$(host_path "$gitconfig"); fi
  localtime=
  if [ -f /etc/localtime ]; then localtime=/etc/localtime; fi
  # Windows has no such file: give the offset of the clock, whose sign is the other way round in TZ.
  zone=
  if [ -n "$windows" ]; then zone=$(date +%z | sed 's/^+\(..\)/UTC-\1:/; s/^-\(..\)/UTC+\1:/'); fi
  docker run --rm --init -i $terminal -e TINI_KILL_PROCESS_GROUP=1 \
    -v "$socket":/var/run/docker.sock -v "$project":"$project" -w "$project" \
    ${TAWA_SIGNING:+-v "$TAWA_SIGNING:$TAWA_SIGNING$mode" -e TAWA_SIGNING} \
    ${gitconfig:+-v "$gitconfig":/root/.gitconfig:ro} \
    ${localtime:+-v "$localtime":/etc/localtime:ro} \
    ${zone:+-e TZ="$zone"} \
    -e TAWA_OWNER -e GIT_OPTIONAL_LOCKS=0 -e GIT_CONFIG_COUNT=6 \
    -e GIT_CONFIG_KEY_0=safe.directory -e GIT_CONFIG_VALUE_0="$project" \
    -e GIT_CONFIG_KEY_1=core.autocrlf -e GIT_CONFIG_VALUE_1="$TAWA_AUTOCRLF" \
    -e GIT_CONFIG_KEY_2=core.checkStat -e GIT_CONFIG_VALUE_2=minimal \
    -e GIT_CONFIG_KEY_3=core.trustctime -e GIT_CONFIG_VALUE_3=false \
    -e GIT_CONFIG_KEY_4=credential.helper -e GIT_CONFIG_VALUE_4= \
    -e GIT_CONFIG_KEY_5=credential.helper -e GIT_CONFIG_VALUE_5='!gh auth git-credential' \
    tawa-dev sh docker/dev/inside.sh "$@"
}

# Without dev.cmd, which does this on Windows: the web app goes to Cloudflare from the PC, with its sign-in of wrangler.
if [ "$1" = publish ] && [ -z "$TAWA_TOKEN_ON_STDIN" ]; then
  case " $* " in
    *" --dry-run "*) web= ;;
    *) web=1 ;;
  esac
  if [ -n "$web" ]; then
    command -v npx > /dev/null || { echo "Node.js is needed for the web app, nothing published." >&2; exit 1; }
    if (cd web && npx --yes wrangler@4 whoami 2>&1) | grep -q "not authenticated"; then
      echo "Not signed in to Cloudflare, nothing published. Run npx wrangler@4 login first." >&2
      exit 1
    fi
  fi
  gh auth token | container "$@"
  if [ -n "$web" ]; then
    (cd web && npx --yes wrangler@4 deploy) || {
      echo "The release is out, but the web app was not published. In the web folder: npx wrangler@4 deploy" >&2
      exit 1
    }
  fi
else
  container "$@"
fi
