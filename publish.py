"""Pushes the committed state, builds and tests it, then puts the signed release, the Windows installer and the Linux app
on the "latest" release of the GitHub repository, and moves the tag of that release to the commit they were built from.

The version, the date of the build, is in the title of the release and in the names of the files. So the links of the
READMEs change with every release: they are rewritten, committed and pushed after the upload."""
import re
import shutil
import subprocess
import sys
from datetime import datetime

import build_linux
import build_windows
from build import ROOT, SIGNING, build, has_key

REPO = "laszlorepassy/tawa"
TAG = "latest"
TASKS = [
    ":app:assembleRelease",
    ":app:testDebugUnitTest",
    ":shared:desktopTest",
    ":shared:testAndroidHostTest",
    ":desktop:test",
    ":domain:test",
]
READMES = ("README.md", "README.hu.md")


def output(*command):
    return subprocess.run(command, cwd=ROOT, check=True, capture_output=True, text=True).stdout.strip()


def gh(*arguments, **options):
    return subprocess.run(["gh", *arguments, "--repo", REPO], cwd=ROOT, **options)


def file_names(version):
    return f"tawa-{version}.apk", f"Tawa-setup-{version}.exe", f"Tawa-{version}-x86_64.AppImage"


def date_readmes(version):
    """Puts the version into the file names of the download links, commits and pushes it."""
    apk, setup, app_image = file_names(version)
    date = r"(?:-\d{4}-\d{2}-\d{2})?"
    names = {rf"\btawa{date}\.apk": apk, rf"\bTawa-setup{date}\.exe": setup, rf"\bTawa{date}-x86_64\.AppImage": app_image}
    for readme in READMES:
        path = ROOT / readme
        lines = path.read_bytes().decode("utf-8").split("\n")
        for i, line in enumerate(lines):
            # Only where the downloaded files are meant: the files of a local build keep their names.
            if "releases/latest/download/" in line or "chmod +x" in line:
                for pattern, name in names.items():
                    line = re.sub(pattern, name, line)
                lines[i] = line
        path.write_bytes("\n".join(lines).encode("utf-8"))
    if output("git", "status", "--porcelain", "--", *READMES):
        subprocess.run(["git", "commit", "-m", f"READMEs: version {version}", "--", *READMES], cwd=ROOT, check=True)
        subprocess.run(["git", "push", "origin", "HEAD"], cwd=ROOT, check=True)


def main():
    if not has_key():
        sys.exit(f"No release key in {SIGNING}, nothing published. Run make_release_key.py first.")
    if output("git", "status", "--porcelain"):
        sys.exit("There are uncommitted changes, nothing published. Commit them first.")
    if subprocess.run(["git", "push", "origin", "HEAD"], cwd=ROOT).returncode != 0:
        sys.exit("Push failed, nothing published.")
    commit = output("git", "rev-parse", "HEAD")
    version = f"{datetime.now():%Y-%m-%d}"
    names = file_names(version)
    apk = ROOT / "out/tawa.apk"  # What build.py makes.
    apk.unlink(missing_ok=True)
    if build([*TASKS, f"-PtawaVersionName={version}"]) != 0 or not apk.exists():
        sys.exit("Build failed, nothing published.")
    setup = ROOT / "out/windows/Tawa-setup.exe"
    setup.unlink(missing_ok=True)
    try:
        build_windows.main(version)
    except subprocess.CalledProcessError:
        sys.exit("The Windows build failed, nothing published.")
    if not setup.exists():
        sys.exit("No Windows installer was made, nothing published.")
    build_linux.APP_IMAGE.unlink(missing_ok=True)
    try:
        build_linux.main(version)
    except subprocess.CalledProcessError:
        sys.exit("The Linux build failed, nothing published.")

    files = [ROOT / "out" / name for name in names]
    for made, file in zip((apk, setup, build_linux.APP_IMAGE), files):
        shutil.copyfile(made, file)

    # The source archives of the release are made from its tag, and have to be the source of these files.
    subprocess.run(["git", "tag", "--force", TAG, commit], cwd=ROOT, check=True)
    subprocess.run(["git", "push", "--force", "origin", f"refs/tags/{TAG}"], cwd=ROOT, check=True)
    title = f"Tawa {version}"  # The apps read the latest version from it, see UpdateCheck.kt.
    notes = f"Version {version}, built locally from {commit} on {datetime.now():%Y-%m-%d %H:%M}."
    if gh("release", "view", TAG, capture_output=True).returncode != 0:
        gh("release", "create", TAG, "--verify-tag", "--title", title, "--notes", notes, check=True)
    gh("release", "upload", TAG, *[str(file) for file in files], "--clobber", check=True)
    assets = gh("release", "view", TAG, "--json", "assets", "--jq", ".assets[].name",
                check=True, capture_output=True, text=True).stdout.split()
    for old in assets:
        if old not in names and old.endswith((".apk", ".exe", ".AppImage")):
            gh("release", "delete-asset", TAG, old, "--yes", check=True)
    gh("release", "edit", TAG, "--title", title, "--notes", notes, "--latest", "--draft=false", "--prerelease=false",
       check=True, capture_output=True)
    date_readmes(version)
    print(f"Published: https://github.com/{REPO}/releases/tag/{TAG}")


if __name__ == "__main__":
    main()
