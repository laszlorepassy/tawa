"""Builds the app in Docker (WSL Debian). Extra arguments are Gradle tasks.

Without them it makes all three apps: out/tawa.apk, the release signed with the key of make_release_key.py
(out/tawa-debug.apk while there is no key), out/windows/Tawa-setup.exe (see build_windows.py) and
out/linux/Tawa.AppImage (see build_linux.py)."""
import os
import subprocess
import sys
from pathlib import Path

import build_linux
import build_windows
from build_source import source_env

ROOT = Path(__file__).resolve().parent
SIGNING = Path(os.environ.get("TAWA_SIGNING") or Path.home() / ".tawa-signing")
KEY_STORE = SIGNING / "release.jks"
PASSWORD = SIGNING / "password"


def wsl_path(path):
    path = Path(path).resolve()
    return f"/mnt/{path.drive[0].lower()}{path.as_posix()[2:]}"


def has_key():
    return KEY_STORE.exists() and PASSWORD.exists()


def build(tasks):
    """Returns the exit code of the build."""
    signing = [f"TAWA_SIGNING={wsl_path(SIGNING)}"] if has_key() else []
    command = ["wsl", "-d", "Debian", "-u", "root", "--cd", str(ROOT), "--",
               *source_env(), *signing, "sh", "docker/run.sh", *tasks]
    return subprocess.run(command).returncode


def main(tasks):
    """Returns the exit code."""
    if tasks:
        return build(tasks)
    code = build([":app:assembleRelease" if has_key() else ":app:assembleDebug"])
    if code != 0:
        return code
    try:
        build_windows.main()
        build_linux.main()
    except subprocess.CalledProcessError as error:
        return error.returncode
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
