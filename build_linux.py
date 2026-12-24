"""Builds the Linux app in Docker (WSL Debian): out/linux/Tawa.AppImage, one file that runs on any desktop Linux of
today (64-bit Intel or AMD)."""
import datetime
import subprocess
import sys
from pathlib import Path

from build_source import source_env

ROOT = Path(__file__).resolve().parent
APP_IMAGE = ROOT / "out" / "linux" / "Tawa.AppImage"


def main(version=None, build_time=""):
    """Only publish.py gives a build time."""
    version = version or datetime.date.today().isoformat()
    command = ["wsl", "-d", "Debian", "-u", "root", "--cd", str(ROOT), "--",
               *source_env(), "sh", "docker/linux/run.sh", version, build_time]
    subprocess.run(command, check=True)
    print(f"{APP_IMAGE} ({APP_IMAGE.stat().st_size / 1e6:.1f} MB)")


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
