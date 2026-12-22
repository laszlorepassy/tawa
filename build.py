"""Builds the app in Docker (WSL Debian). Extra arguments are Gradle tasks.

Without them it makes out/tawa.apk, the release signed with the key of make_release_key.py, or
out/tawa-debug.apk while there is no key."""
import os
import subprocess
import sys
from pathlib import Path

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
    signing = ["env", f"TAWA_SIGNING={wsl_path(SIGNING)}"] if has_key() else []
    command = ["wsl", "-d", "Debian", "-u", "root", "--cd", str(ROOT), "--", *signing, "sh", "docker/run.sh", *tasks]
    return subprocess.run(command).returncode


if __name__ == "__main__":
    sys.exit(build(sys.argv[1:] or [":app:assembleRelease" if has_key() else ":app:assembleDebug"]))
