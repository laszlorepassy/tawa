#!/bin/sh
# Run inside the container: packs /out/Tawa into /out/Tawa-setup.exe. $1 = the version.
set -e
size=$(du -sk /out/Tawa | cut -f1)
makensis -V2 -INPUTCHARSET UTF8 -DVERSION="$1" -DSIZE="$size" -DFILES=/out/Tawa -DOUTPUT=/out/Tawa-setup.exe /src/docker/windows/tawa.nsi
