#!/bin/sh
# Runs the instrumented tests on an Android 17 emulator in Docker.
#
# ./dev.sh test            everything: before publishing a change of the database, backup, reminders or timer
# ./dev.sh test --quick    the main path through the app, database, backup, reminders, timer and mantras
# ./dev.sh test --screens  no tests, only screenshots of the main screens into out/screens
#
# The report is out/androidTest/report/index.html. Extra arguments go to Gradle, for example one class:
# ./dev.sh test -Pandroid.testInstrumentationRunnerArguments.class=hu.repassylaszlo.tawa.e2e.CoreFlowE2ETest
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

PACKAGE=hu.repassylaszlo.tawa.
CLASSES=-Pandroid.testInstrumentationRunnerArguments.class=
QUICK="core.data.MigrationTest e2e.CoreFlowE2ETest portability.BackupRoundTripTest reminding.AnswerWorkerTest
reminding.SittingRecorderTest scheduling.ReconcileWorkerTest scheduling.ReminderFireWorkerTest tracking.MantrasScreenTest"
SCREENS="core.ui.ScreensRealRenderTest"

# The argument of the instrumentation runner for these classes, given by their names in the package of the app.
class_argument() {
  argument=$CLASSES
  separator=
  for name in $1; do
    argument=$argument$separator$PACKAGE$name
    separator=,
  done
  printf %s "$argument"
}

# The screenshots arrive in the log, as numbered base64 pieces under one tag for each screen. Each one goes into
# out/screens, named after the screen: ScreenStatisticsChart becomes statistics-chart.png.
save_screens() {
  target=out/screens
  mkdir -p "$target"
  tab=$(printf '\t')
  find out/androidTest/results -name 'logcat-*.txt' -exec cat {} + 2> /dev/null | LC_ALL=C awk '
    function kebab(text,   result, i, c) {
      result = ""
      for (i = 1; i <= length(text); i++) {
        c = substr(text, i, 1)
        if (i > 1 && c ~ /[A-Z]/) result = result "-"
        result = result c
      }
      return tolower(result)
    }
    {
      line = $0
      while (match(line, /(^|[^A-Za-z0-9_])Screen[A-Za-z0-9_]+[ \t]*: [0-9]+\/[0-9]+:[^ \t\r]+/)) {
        found = substr(line, RSTART, RLENGTH)
        line = substr(line, RSTART + RLENGTH)
        if (found !~ /^Screen/) found = substr(found, 2)
        split(found, parts, ":")
        tag = parts[1]
        sub(/[ \t]+$/, "", tag)
        position = parts[2]
        gsub(/[ \t]/, "", position)
        split(position, numbers, "/")
        piece[tag, numbers[2] + 0, numbers[1] + 0] = parts[3]
        seen[tag, numbers[2] + 0] = 1
      }
    }
    END {
      for (entry in seen) {
        split(entry, key, SUBSEP)
        tag = key[1]
        count = key[2] + 0
        complete = 1
        data = ""
        for (i = 1; i <= count; i++) {
          if (!((tag, count, i) in piece)) {
            complete = 0
            break
          }
          data = data piece[tag, count, i]
        }
        name = tag
        sub(/^Screen/, "", name)
        if (complete) print "ok\t" kebab(name) "\t" data
        else print "incomplete\t" tag "\t"
      }
    }' | sort | while IFS=$tab read -r kind name data; do
    if [ "$kind" = ok ]; then
      printf %s "$data" | base64 -d > "$target/$name.png"
      echo "$target/$name.png"
    else
      echo "$name: incomplete in the log"
    fi
  done
}

screens=
quick=
count=$#
i=0
while [ $i -lt $count ]; do
  argument=$1
  shift
  i=$((i + 1))
  case $argument in
    --screens) screens=1 ;;
    --quick) quick=1 ;;
    *) set -- "$@" "$argument" ;;
  esac
done
if [ -n "$screens" ]; then
  set -- -Pscreens "$(class_argument "$SCREENS")" "$@"
elif [ -n "$quick" ]; then
  set -- "$(class_argument "$QUICK")" "$@"
fi

status=0
sh docker/test.sh "$@" || status=$?
if [ -n "$screens" ]; then
  save_screens
fi
exit $status
