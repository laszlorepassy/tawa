#!/bin/sh
# Pushes the committed state, builds and tests it, then puts the signed release, the Windows installer and the Linux
# app on the "latest" release of the GitHub repository, and moves the tag of that release to the commit they were
# built from. It builds the web app into out/web too; dev.sh or dev.cmd puts it on Cloudflare after this script.
#
# ./dev.sh publish             the version is the date of today
# ./dev.sh publish 2026-12-25  the version is this date
# ./dev.sh publish --dry-run   only checks and shows what it would do: nothing is built, pushed or changed
#
# The version is in the title of the release and in the names of the files, but not in that of the Linux app: that
# file is the installed app itself, and a new one has to take the place of the old one for the launchers made for it
# to go on working. So the links of the READMEs change with every release: they are rewritten, committed and pushed
# after the upload. The time of the build is in the three apps and in the notes of the release: by it the apps notice
# a newer build of the same version.
#
# The files of the earlier version are deleted from the release, and their download counts with them. So these are
# first written into download-counts.csv, which stays on this PC; without that nothing is published.
#
# dev.sh gives the sign-in of the gh of the PC in GH_TOKEN, and Git asks gh for it.
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

REPO=laszlorepassy/tawa
TAG=latest
TASKS=":app:assembleRelease :app:testDebugUnitTest :shared:desktopTest :shared:testAndroidHostTest :desktop:test :domain:jvmTest"
# On its own: with the others at once it runs out of memory.
WEB_TASKS=":web:siteWithServiceWorker"
DOWNLOADS=download-counts.csv
# In parallel the builds of a release run out of memory. The scripts of the docker folder give this to Gradle.
export TAWA_GRADLE_FLAGS="--no-parallel --max-workers=1"

usage() {
  fail "Usage: ./dev.sh publish [--dry-run] [YYYY-MM-DD]"
}

# The names of the files of a version: the Linux app keeps its name.
file_names() {
  echo "tawa-$1.apk Tawa-setup-$1.exe Tawa-x86_64.AppImage"
}

# The first date in a text, YYYY-MM-DD, or nothing.
date_in() {
  printf '%s\n' "$1" | grep -oE '[0-9]{4}-[0-9]{2}-[0-9]{2}' | head -n 1 || true
}

# The date to publish as: the one given, or today.
version_in() {
  if [ $# -eq 0 ]; then
    date +%Y-%m-%d
    return 0
  fi
  [ $# -eq 1 ] || usage
  version=$(date -d "$1" +%Y-%m-%d 2> /dev/null) || version=
  [ "$version" = "$1" ] || usage
  echo "$version"
}

# Sets RELEASED, the version of the release, and EARLIER, its app files with their download counts, one "name count"
# a line. Both are empty while there is no release.
published_files() {
  RELEASED=
  EARLIER=
  if ! name=$(gh release view "$TAG" --repo "$REPO" --json name --jq .name 2>&1); then
    case $name in
      *"release not found"*) return 0 ;;
    esac
    fail "The download counts could not be read, nothing published. $name"
  fi
  RELEASED=$(date_in "$name")
  EARLIER=$(gh release view "$TAG" --repo "$REPO" --json assets --jq \
    '.assets[] | select(.name | endswith(".apk") or endswith(".exe") or endswith(".AppImage")) | "\(.name) \(.downloadCount)"')
}

# Adds a line for each file of the release: when it was read, the version of the file, its name and how often it was
# downloaded. A file without a version in its name is of the released one. Lines are CRLF, as before.
log_downloads() {
  [ -n "$EARLIER" ] || return 0
  now=$(date +'%Y-%m-%d %H:%M')
  {
    if [ ! -s "$DOWNLOADS" ]; then
      printf 'date,version,file,downloads\r\n'
    fi
    printf '%s\n' "$EARLIER" | grep . | LC_ALL=C sort | while read -r name count; do
      version=$(date_in "$name")
      [ -n "$version" ] || version=$1
      printf '%s,%s,%s,%s\r\n' "$now" "$version" "$name" "$count"
    done
  } >> "$DOWNLOADS" || fail "The download counts could not be written, nothing published."
}

# Puts the version into the file names of the download links of the READMEs, then commits and pushes them.
date_readmes() {
  version=$1
  for readme in README.md README.hu.md; do
    # Only where the downloaded files are meant: the files of a local build keep their names.
    sed -i -E "/releases\/latest\/download\/|chmod \+x/{
      s/\btawa(-[0-9]{4}-[0-9]{2}-[0-9]{2})?\.apk/tawa-$version.apk/g
      s/\bTawa-setup(-[0-9]{4}-[0-9]{2}-[0-9]{2})?\.exe/Tawa-setup-$version.exe/g
      s/\bTawa(-[0-9]{4}-[0-9]{2}-[0-9]{2})?-x86_64\.AppImage/Tawa-x86_64.AppImage/g
    }" "$readme"
  done
  if [ -n "$(git status --porcelain -- README.md README.hu.md)" ]; then
    git commit -m "READMEs: version $version" -- README.md README.hu.md
    git push origin HEAD
  fi
}

# Asks Git and GitHub for all that can be asked without changing anything.
dry_run() {
  version=$1
  for target in HEAD "+HEAD:refs/tags/$TAG"; do
    git push --dry-run origin "$target" || fail "The push would fail."
  done
  [ "$(gh api "repos/$REPO" --jq .permissions.push)" = true ] || fail "This sign-in may not change $REPO."
  published_files
  names=$(file_names "$version")
  echo
  echo "Would push and publish $(git rev-parse --short HEAD) as $version."
  echo "Would build and test: $TASKS $WEB_TASKS, the Windows and the Linux app."
  echo "On the release now: ${RELEASED:-nothing}"
  printf '%s\n' "$EARLIER" | grep . | while read -r name count; do
    case " $names " in
      *" $name "*) action=replaced ;;
      *) action=deleted ;;
    esac
    echo "  $name: $count downloads, would be $action"
  done
  echo "Would upload: $(echo "$names" | sed 's/ /, /g')"
  echo "Would then put the web app on Cloudflare."
  echo "Nothing was built, pushed or changed."
}

dry=
arguments=
for argument in "$@"; do
  case $argument in
    --dry-run) dry=1 ;;
    *) arguments="$arguments $argument" ;;
  esac
done
# shellcheck disable=SC2086
version=$(version_in $arguments)
if ! has_key; then
  fail "No release key in $SIGNING, nothing published. Run ./dev.sh key first."
fi
if [ -n "$(git status --porcelain)" ]; then
  fail "There are uncommitted changes, nothing published. Commit them first."
fi
# The READMEs are committed at the very end.
if ! git var GIT_COMMITTER_IDENT > /dev/null 2>&1; then
  fail "Git does not know who commits, nothing published. Set user.name and user.email."
fi
if [ -n "$dry" ]; then
  dry_run "$version"
  exit 0
fi

git push origin HEAD || fail "Push failed, nothing published."
commit=$(git rev-parse HEAD)
# One time for all: an app offers the build of the release only if it is later.
built_time=$(date -u +%Y-%m-%dT%H:%M:%SZ)
built_local=$(date +'%Y-%m-%d %H:%M')
apk=out/tawa.apk # What build.sh makes.
rm -f "$apk"
rm -rf out/web
# shellcheck disable=SC2086
if ! build_app $TASKS "-PtawaVersionName=$version" "-PtawaBuildTime=$built_time" || [ ! -f "$apk" ]; then
  fail "Build failed, nothing published."
fi
# shellcheck disable=SC2086
if ! build_app $WEB_TASKS "-PtawaVersionName=$version" "-PtawaBuildTime=$built_time" || [ ! -f out/web/index.html ]; then
  fail "The web build failed, nothing published."
fi
rm -f out/windows/Tawa-setup.exe
if ! sh scripts/build_windows.sh "$version" "$built_time"; then
  fail "The Windows build failed, nothing published."
fi
[ -f out/windows/Tawa-setup.exe ] || fail "No Windows installer was made, nothing published."
rm -f out/linux/Tawa.AppImage
if ! sh scripts/build_linux.sh "$version" "$built_time"; then
  fail "The Linux build failed, nothing published."
fi

set -- $(file_names "$version")
apk_file=out/$1
setup_file=out/$2
app_file=out/$3
cp "$apk" "$apk_file"
cp out/windows/Tawa-setup.exe "$setup_file"
cp out/linux/Tawa.AppImage "$app_file"

# Before anything changes there: a file uploaded under the same name starts from zero too.
published_files
log_downloads "$RELEASED"

# The source archives of the release are made from its tag, and have to be the source of these files.
git tag --force "$TAG" "$commit"
git push --force origin "refs/tags/$TAG"
title="Tawa $version" # The apps read the latest version from it, see UpdateCheck.kt.
notes="Version $version, built locally from $commit on $built_local.

Tawa költözik a webre (https://tawa.repassylaszlo.hu). Mentsd el az adataidat ebben az appban (További › Mentés és visszatöltés), töltsd vissza a webes appban, majd távolítsd el ezt.
Tawa is moving to the web (https://tawa.repassylaszlo.hu). Save your data in this app (More › Backup and restore), load it in the web app, then uninstall this one.

Build time: $built_time"
if ! gh release view "$TAG" --repo "$REPO" > /dev/null 2>&1; then
  gh release create "$TAG" --repo "$REPO" --verify-tag --title "$title" --notes "$notes"
fi
gh release upload "$TAG" --repo "$REPO" "$apk_file" "$setup_file" "$app_file" --clobber
printf '%s\n' "$EARLIER" | grep . | while read -r old count; do # Only what is in the log.
  case " $(file_names "$version") " in
    *" $old "*) ;;
    *) gh release delete-asset "$TAG" --repo "$REPO" "$old" --yes ;;
  esac
done
gh release edit "$TAG" --repo "$REPO" --title "$title" --notes "$notes" --latest --draft=false --prerelease=false \
  > /dev/null
date_readmes "$version"
echo "Published: https://github.com/$REPO/releases/tag/$TAG"
