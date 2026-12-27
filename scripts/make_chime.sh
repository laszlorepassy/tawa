#!/bin/sh
# Makes the sounds a sitting can begin and end with into app/src/main/res/raw: see GongSound.kt. Run: ./dev.sh chime
set -e
cd "$(dirname "$0")/.."

OUT_DIR=app/src/main/res/raw sh scripts/tool.sh chime /out
