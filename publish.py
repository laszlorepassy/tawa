"""Pushes the committed state, builds and tests it, then puts the signed release, tawa-<today>.apk, and the Windows
installer, Tawa-setup-<today>.exe, on the "latest" release of the GitHub repository."""
import shutil
import subprocess
import sys
from datetime import datetime

import build_windows
from build import ROOT, SIGNING, build, has_key

REPO = "laszlorepassy/tawa"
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
    commit = output("git", "rev-parse", "--short", "HEAD")
    version = f"{datetime.now():%Y-%m-%d}"
    apk = ROOT / "out/tawa.apk"
    apk.unlink(missing_ok=True)
    if build([*TASKS, f"-PtawaVersionName={version}"]) != 0 or not apk.exists():
        sys.exit("Build failed, nothing published.")
    setup = ROOT / "out/windows/Tawa-setup.exe"
    setup.unlink(missing_ok=True)
    try:
        build_windows.main()
    except subprocess.CalledProcessError:
        sys.exit("The Windows build failed, nothing published.")
    if not setup.exists():
        sys.exit("No Windows installer was made, nothing published.")

    if gh("release", "view", "latest", capture_output=True).returncode != 0:
        gh("release", "create", "latest", "--title", "Latest build", "--notes", "", check=True)
    names = [f"tawa-{version}.apk", f"Tawa-setup-{version}.exe"]
    for built, name in zip((apk, setup), names):
        shutil.copyfile(built, ROOT / "out" / name)
    gh("release", "upload", "latest", *[f"out/{name}" for name in names], "--clobber", check=True)
    assets = gh("release", "view", "latest", "--json", "assets", "--jq", ".assets[].name",
                check=True, capture_output=True, text=True).stdout.split()
    for old in assets:
        if old not in names and old.endswith((".apk", ".exe")):
            gh("release", "delete-asset", "latest", old, "--yes", check=True)
    notes = f"Built locally from {commit} on {datetime.now():%Y-%m-%d %H:%M}."
    gh("release", "edit", "latest", "--notes", notes, check=True, capture_output=True)
    print(f"Published: https://github.com/{REPO}/releases/tag/latest")


if __name__ == "__main__":
    main()
