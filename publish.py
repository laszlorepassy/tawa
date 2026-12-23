"""Pushes the committed state, builds and tests it, then puts the signed release, the Windows installer and the Linux app
on the "latest" release of the GitHub repository, and moves the tag of that release to the commit they were built from.

The names of the files never change, so https://github.com/laszlorepassy/tawa/releases/latest/download/<name> is always
the newest one. The date of the build, which is the version, is in the title of the release."""
import shutil
import subprocess
import sys
from datetime import datetime

import build_linux
import build_windows
from build import ROOT, SIGNING, build, has_key

REPO = "laszlorepassy/tawa"
TAG = "latest"
APK, SETUP, APP_IMAGE = NAMES = ("tawa.apk", "Tawa-setup.exe", "Tawa-x86_64.AppImage")  # The READMEs link to these.
TASKS = [
    ":app:assembleRelease",
    ":app:testDebugUnitTest",
    ":shared:desktopTest",
    ":shared:testAndroidHostTest",
    ":domain:test",
]


def output(*command):
    return subprocess.run(command, cwd=ROOT, check=True, capture_output=True, text=True).stdout.strip()


def gh(*arguments, **options):
    return subprocess.run(["gh", *arguments, "--repo", REPO], cwd=ROOT, **options)


def main():
    if not has_key():
        sys.exit(f"No release key in {SIGNING}, nothing published. Run make_release_key.py first.")
    if output("git", "status", "--porcelain"):
        sys.exit("There are uncommitted changes, nothing published. Commit them first.")
    if subprocess.run(["git", "push", "origin", "HEAD"], cwd=ROOT).returncode != 0:
        sys.exit("Push failed, nothing published.")
    commit = output("git", "rev-parse", "HEAD")
    version = f"{datetime.now():%Y-%m-%d}"
    apk = ROOT / "out" / APK
    apk.unlink(missing_ok=True)
    if build([*TASKS, f"-PtawaVersionName={version}"]) != 0 or not apk.exists():
        sys.exit("Build failed, nothing published.")
    setup = ROOT / "out/windows" / SETUP
    setup.unlink(missing_ok=True)
    try:
        build_windows.main()
    except subprocess.CalledProcessError:
        sys.exit("The Windows build failed, nothing published.")
    if not setup.exists():
        sys.exit("No Windows installer was made, nothing published.")
    build_linux.APP_IMAGE.unlink(missing_ok=True)
    try:
        build_linux.main()
    except subprocess.CalledProcessError:
        sys.exit("The Linux build failed, nothing published.")

    app_image = ROOT / "out" / APP_IMAGE
    shutil.copyfile(build_linux.APP_IMAGE, app_image)

    # The source archives of the release are made from its tag, and have to be the source of these files.
    subprocess.run(["git", "tag", "--force", TAG, commit], cwd=ROOT, check=True)
    subprocess.run(["git", "push", "--force", "origin", f"refs/tags/{TAG}"], cwd=ROOT, check=True)
    title = f"Tawa {version}"
    notes = f"Version {version}, built locally from {commit} on {datetime.now():%Y-%m-%d %H:%M}."
    if gh("release", "view", TAG, capture_output=True).returncode != 0:
        gh("release", "create", TAG, "--verify-tag", "--title", title, "--notes", notes, check=True)
    gh("release", "upload", TAG, *[str(file) for file in (apk, setup, app_image)], "--clobber", check=True)
    assets = gh("release", "view", TAG, "--json", "assets", "--jq", ".assets[].name",
                check=True, capture_output=True, text=True).stdout.split()
    for old in assets:
        if old not in NAMES and old.endswith((".apk", ".exe", ".AppImage")):
            gh("release", "delete-asset", TAG, old, "--yes", check=True)
    gh("release", "edit", TAG, "--title", title, "--notes", notes, "--latest", "--draft=false", "--prerelease=false",
       check=True, capture_output=True)
    print(f"Published: https://github.com/{REPO}/releases/tag/{TAG}")


if __name__ == "__main__":
    main()
