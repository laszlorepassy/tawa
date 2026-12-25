"""Runs the instrumented tests on an Android 17 emulator in Docker.

./dev.sh test            everything: before publishing a change of the database, backup, reminders or timer
./dev.sh test --quick    the main path through the app, database, backup, reminders, timer and mantras
./dev.sh test --screens  no tests, only screenshots of the main screens into out/screens

The report is out/androidTest/report/index.html. Extra arguments go to Gradle, for example one class:
./dev.sh test -Pandroid.testInstrumentationRunnerArguments.class=hu.repassylaszlo.tawa.e2e.CoreFlowE2ETest"""
import base64
import re
import subprocess
import sys

from build import ROOT
from build_source import source_env

PACKAGE = "hu.repassylaszlo.tawa."
CLASSES = "-Pandroid.testInstrumentationRunnerArguments.class="
QUICK = [
    "core.data.MigrationTest",
    "e2e.CoreFlowE2ETest",
    "portability.BackupRoundTripTest",
    "reminding.AnswerWorkerTest",
    "reminding.SittingRecorderTest",
    "scheduling.ReconcileWorkerTest",
    "scheduling.ReminderFireWorkerTest",
    "tracking.MantrasScreenTest",
]
SCREENS = ["core.ui.ScreensRealRenderTest"]


def class_argument(names):
    return CLASSES + ",".join(PACKAGE + name for name in names)


def save_screens():
    """The screenshots arrive in the log, as numbered base64 pieces under one tag for each screen."""
    pieces = {}
    for log in (ROOT / "out/androidTest/results").rglob("logcat-*.txt"):
        for tag, number, count, data in re.findall(
                r"\b(Screen\w+)\s*: (\d+)/(\d+):(\S+)", log.read_text("utf-8", "replace")):
            pieces.setdefault((tag, int(count)), {})[int(number)] = data
    target = ROOT / "out/screens"
    target.mkdir(parents=True, exist_ok=True)
    for (tag, count), found in sorted(pieces.items()):
        if len(found) < count:
            print(f"{tag}: incomplete in the log")
            continue
        name = re.sub(r"(?<!^)(?=[A-Z])", "-", tag.removeprefix("Screen")).lower()
        (target / f"{name}.png").write_bytes(base64.b64decode("".join(found[i] for i in range(1, count + 1))))
        print(target / f"{name}.png")


if __name__ == "__main__":
    arguments = sys.argv[1:]
    screens = "--screens" in arguments
    if screens:
        arguments = ["-Pscreens", class_argument(SCREENS)] + [a for a in arguments if a != "--screens"]
    elif "--quick" in arguments:
        arguments = [class_argument(QUICK)] + [a for a in arguments if a != "--quick"]
    code = subprocess.run(["sh", "docker/test.sh", *arguments], cwd=ROOT, env=source_env()).returncode
    if screens:
        save_screens()
    sys.exit(code)
