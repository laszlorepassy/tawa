"""Pushes the committed state, builds and tests it, then puts the signed release, the Windows installer and the Linux app
on the "latest" release of the GitHub repository, and moves the tag of that release to the commit they were built from.

./dev.sh publish             the version is the date of today
./dev.sh publish 2026-12-25  the version is this date
./dev.sh publish --dry-run   only checks and shows what it would do: nothing is built, pushed or changed

The version is in the title of the release and in the names of the files, but not in that of the Linux app: that file is
the installed app itself, and a new one has to take the place of the old one for the launchers made for it to go on
working. So the links of the READMEs change with every release: they are rewritten, committed and pushed after the upload. The time of the build is in the three apps and in the
notes of the release: by it the apps notice a newer build of the same version.

The files of the earlier version are deleted from the release, and their download counts with them. So these are first
written into download-counts.csv, which stays on this PC; without that nothing is published.

dev.sh gives the sign-in of the gh of the PC in GH_TOKEN, and Git asks gh for it."""
import csv
import json
import re
import shutil
import subprocess
import sys
from datetime import datetime, timezone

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
    ":domain:jvmTest",
]
READMES = ("README.md", "README.hu.md")
DOWNLOADS = ROOT / "download-counts.csv"


def output(*command):
    return subprocess.run(command, cwd=ROOT, check=True, capture_output=True, text=True).stdout.strip()


def gh(*arguments, **options):
    return subprocess.run(["gh", *arguments, "--repo", REPO], cwd=ROOT, **options)


def file_names(version):
    return f"tawa-{version}.apk", f"Tawa-setup-{version}.exe", "Tawa-x86_64.AppImage"


def version_in(arguments):
    """The date to publish as."""
    if not arguments:
        return f"{datetime.now():%Y-%m-%d}"
    try:
        version = f"{datetime.strptime(arguments[0], '%Y-%m-%d'):%Y-%m-%d}"
    except ValueError:
        version = None
    if arguments != [version]:
        sys.exit("Usage: ./dev.sh publish [--dry-run] [YYYY-MM-DD]")
    return version


def release_notes(version, commit, built):
    """The apps read the last line, see UpdateCheck.kt."""
    return (f"Version {version}, built locally from {commit} on {built.astimezone():%Y-%m-%d %H:%M}.\n\n"
            f"Build time: {build_time(built)}")


def build_time(built):
    return f"{built:%Y-%m-%dT%H:%M:%SZ}"


def date_in(text):
    found = re.search(r"\d{4}-\d{2}-\d{2}", text)
    return found.group() if found else ""


def published_files():
    """The version on the release, and the download count of each app file there; none while there is no release."""
    found = gh("release", "view", TAG, "--json", "name,assets", capture_output=True, text=True, encoding="utf-8")
    if found.returncode != 0:
        if "release not found" in found.stderr:
            return "", {}
        sys.exit(f"The download counts could not be read, nothing published. {found.stderr.strip()}")
    release = json.loads(found.stdout)
    return date_in(release["name"]), {asset["name"]: asset["downloadCount"] for asset in release["assets"]
                                      if asset["name"].endswith((".apk", ".exe", ".AppImage"))}


def log_downloads(released, counts, now, log=DOWNLOADS):
    """Adds a line for each file: when it was read, the version of the file, its name and how often it was downloaded.
    A file without a version in its name is of the [released] one."""
    if not counts:
        return
    try:
        is_new = not log.exists() or log.stat().st_size == 0
        with log.open("a", encoding="utf-8", newline="") as file:
            lines = csv.writer(file)
            if is_new:
                lines.writerow(["date", "version", "file", "downloads"])
            for name, count in sorted(counts.items()):
                lines.writerow([f"{now:%Y-%m-%d %H:%M}", date_in(name) or released, name, count])
    except OSError as error:
        sys.exit(f"The download counts could not be written, nothing published. {error}")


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


def dry_run(version):
    """Asks Git and GitHub for all that can be asked without changing anything."""
    for target in ("HEAD", f"+HEAD:refs/tags/{TAG}"):
        if subprocess.run(["git", "push", "--dry-run", "origin", target], cwd=ROOT).returncode != 0:
            sys.exit("The push would fail.")
    if output("gh", "api", f"repos/{REPO}", "--jq", ".permissions.push") != "true":
        sys.exit(f"This sign-in may not change {REPO}.")
    released, earlier = published_files()
    names = file_names(version)
    print(f"\nWould push and publish {output('git', 'rev-parse', '--short', 'HEAD')} as {version}.")
    print(f"Would build and test: {' '.join(TASKS)}, the Windows and the Linux app.")
    print(f"On the release now: {released or 'nothing'}")
    for name, count in earlier.items():
        print(f"  {name}: {count} downloads, would be {'replaced' if name in names else 'deleted'}")
    print(f"Would upload: {', '.join(names)}")
    print("Nothing was built, pushed or changed.")


def main(arguments):
    dry = "--dry-run" in arguments
    version = version_in([argument for argument in arguments if argument != "--dry-run"])
    if not has_key():
        sys.exit(f"No release key in {SIGNING}, nothing published. Run ./dev.sh key first.")
    if output("git", "status", "--porcelain"):
        sys.exit("There are uncommitted changes, nothing published. Commit them first.")
    # The READMEs are committed at the very end.
    if subprocess.run(["git", "var", "GIT_COMMITTER_IDENT"], cwd=ROOT, stdout=subprocess.DEVNULL).returncode != 0:
        sys.exit("Git does not know who commits, nothing published. Set user.name and user.email.")
    if dry:
        dry_run(version)
        return
    if subprocess.run(["git", "push", "origin", "HEAD"], cwd=ROOT).returncode != 0:
        sys.exit("Push failed, nothing published.")
    commit = output("git", "rev-parse", "HEAD")
    built = datetime.now(timezone.utc)  # One for all: an app offers the build of the release only if it is later.
    names = file_names(version)
    apk = ROOT / "out/tawa.apk"  # What build.py makes.
    apk.unlink(missing_ok=True)
    if build([*TASKS, f"-PtawaVersionName={version}", f"-PtawaBuildTime={build_time(built)}"]) != 0 or not apk.exists():
        sys.exit("Build failed, nothing published.")
    setup = ROOT / "out/windows/Tawa-setup.exe"
    setup.unlink(missing_ok=True)
    try:
        build_windows.main(version, build_time(built))
    except subprocess.CalledProcessError:
        sys.exit("The Windows build failed, nothing published.")
    if not setup.exists():
        sys.exit("No Windows installer was made, nothing published.")
    build_linux.APP_IMAGE.unlink(missing_ok=True)
    try:
        build_linux.main(version, build_time(built))
    except subprocess.CalledProcessError:
        sys.exit("The Linux build failed, nothing published.")

    files = [ROOT / "out" / name for name in names]
    for made, file in zip((apk, setup, build_linux.APP_IMAGE), files):
        shutil.copyfile(made, file)

    # Before anything changes there: a file uploaded under the same name starts from zero too.
    released, earlier = published_files()
    log_downloads(released, earlier, datetime.now())

    # The source archives of the release are made from its tag, and have to be the source of these files.
    subprocess.run(["git", "tag", "--force", TAG, commit], cwd=ROOT, check=True)
    subprocess.run(["git", "push", "--force", "origin", f"refs/tags/{TAG}"], cwd=ROOT, check=True)
    title = f"Tawa {version}"  # The apps read the latest version from it, see UpdateCheck.kt.
    notes = release_notes(version, commit, built)
    if gh("release", "view", TAG, capture_output=True).returncode != 0:
        gh("release", "create", TAG, "--verify-tag", "--title", title, "--notes", notes, check=True)
    gh("release", "upload", TAG, *[str(file) for file in files], "--clobber", check=True)
    for old in earlier:  # Only what is in the log.
        if old not in names:
            gh("release", "delete-asset", TAG, old, "--yes", check=True)
    gh("release", "edit", TAG, "--title", title, "--notes", notes, "--latest", "--draft=false", "--prerelease=false",
       check=True, capture_output=True)
    date_readmes(version)
    print(f"Published: https://github.com/{REPO}/releases/tag/{TAG}")


if __name__ == "__main__":
    main(sys.argv[1:])
