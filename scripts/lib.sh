# Shared by the scripts. Source it after changing to the folder of the project.
# They run in the tawa-dev container, or on Linux by a user allowed to use Docker.

SIGNING=${TAWA_SIGNING:-$HOME/.tawa-signing}
KEY_STORE=$SIGNING/release.jks
PASSWORD_FILE=$SIGNING/password

fail() {
  echo "$@" >&2
  exit 1
}

has_key() {
  [ -f "$KEY_STORE" ] && [ -f "$PASSWORD_FILE" ]
}

# What About shows beside the version: the branch and the commit, with a * if tracked files have changed since.
# Empty without Git.
built_from() {
  commit=$(git rev-parse --short HEAD 2> /dev/null) || return 0
  branch=$(git branch --show-current 2> /dev/null) || branch=
  changed=$(git status --porcelain --untracked-files=no 2> /dev/null) || changed=
  printf '%s%s%s' "${branch:+$branch@}" "$commit" "${changed:+*}"
}

# The source of the build: the apps show it, and the scripts of the docker folder give it to the build.
TAWA_SOURCE=$(built_from)
export TAWA_SOURCE

# Builds with Gradle in Docker, with the release key if there is one. Gives the exit code of the build.
build_app() {
  unset TAWA_SIGNING
  if has_key; then
    TAWA_SIGNING=$SIGNING
    export TAWA_SIGNING
  fi
  sh docker/run.sh "$@"
}

# Prints a file and its size in megabytes, as the build scripts did.
show_made() {
  size=$(stat -c %s "$1")
  printf '%s (%s MB)\n' "$1" "$(awk -v size="$size" 'BEGIN { printf "%.1f", size / 1000000 }')"
}
