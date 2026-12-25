"""Builds the app in Docker. Extra arguments are Gradle tasks.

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

ROOT = Path(__file__).resolve().parent.parent
SIGNING = Path(os.environ.get("TAWA_SIGNING") or Path.home() / ".tawa-signing")
KEY_STORE = SIGNING / "release.jks"
PASSWORD = SIGNING / "password"


def has_key():
    return KEY_STORE.exists() and PASSWORD.exists()


def build(tasks):
    """Returns the exit code of the build."""
    env = source_env()
    env.pop("TAWA_SIGNING", None)
    if has_key():
        env["TAWA_SIGNING"] = str(SIGNING)
    return subprocess.run(["sh", "docker/run.sh", *tasks], cwd=ROOT, env=env).returncode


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
