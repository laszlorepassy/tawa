"""Which source the apps are built from: About shows it beside the version."""
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def git(*arguments):
    return subprocess.run(["git", *arguments], cwd=ROOT, capture_output=True, text=True, check=True).stdout.strip()


def built_from():
    """The branch and the commit, main@8c88871, with a * if tracked files have changed since; empty without Git."""
    try:
        commit = git("rev-parse", "--short", "HEAD")
        branch = git("branch", "--show-current")
        changed = git("status", "--porcelain", "--untracked-files=no")
    except (OSError, subprocess.CalledProcessError):
        return ""
    return (f"{branch}@" if branch else "") + commit + ("*" if changed else "")


def source_env():
    """The start of a command for `wsl --`, which gives it to the scripts of the docker folder."""
    # Quoted for the shell of WSL. A branch name cannot have a space, but it can have a quote or a dollar sign.
    quoted = built_from().replace("'", "'\\''")
    return ["env", f"TAWA_SOURCE='{quoted}'"]
