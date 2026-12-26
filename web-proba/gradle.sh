#!/bin/sh
# Runs Gradle on a copy of the working tree, in a container that stays up, so that later builds are quick.
#   sh web-proba/gradle.sh :shared:desktopTest --tests '*SyncSampleTest'
# It needs the image of web-proba/build.sh. Only the changed files are copied; the whole log is /tmp/g.log in it.
# In the end: docker rm -f tawa-webwork && docker volume rm tawa-webwork
SRC=$(cd "$(dirname "$0")/.." && pwd)
docker inspect tawa-webwork >/dev/null 2>&1 || docker run -d --init --name tawa-webwork -v $SRC:/src:ro -v tawa-gradle:/root/.gradle -v tawa-android:/root/.android -v tawa-webwork:/work tawa-web-proba sleep infinity >/dev/null
docker start tawa-webwork >/dev/null
docker exec tawa-webwork sh -c '
export LC_ALL=C.UTF-8
cd /work
find . -type d \( -name build -o -name .gradle -o -name node_modules -o -name .kotlin -o -name kotlin-js-store \) -prune -o -type f -print | LC_ALL=C sort > /tmp/old
cd /src
find . -type d \( -name build -o -name .gradle -o -name node_modules -o -name .kotlin -o -name .git -o -name out -o -name relay -o -name .tawa-signing -o -name web-proba -o -name kotlin-js-store \) -prune -o -type f -print | LC_ALL=C sort > /tmp/new
LC_ALL=C comm -23 /tmp/old /tmp/new | (cd /work; xargs -r -d "\n" rm -f)
touch /tmp/stamp.next
if [ -f /tmp/stamp ]; then
  { LC_ALL=C comm -13 /tmp/old /tmp/new; find . -type d \( -name build -o -name .gradle -o -name node_modules -o -name .kotlin -o -name .git -o -name out -o -name relay -o -name .tawa-signing -o -name web-proba -o -name kotlin-js-store \) -prune -o -type f \( -newer /tmp/stamp -o -cnewer /tmp/stamp \) -print; } | sort -u > /tmp/copy
else cp /tmp/new /tmp/copy; fi
tar -cf - -T /tmp/copy | tar -xf - -C /work && mv /tmp/stamp.next /tmp/stamp
echo "copied $(wc -l < /tmp/copy) at $(date +%T)"
cd /work; sed -i "s/\r$//" gradlew
sh gradlew --console=plain "$@" > /tmp/g.log 2>&1; r=$?
grep -E "^(e: |FAILURE|BUILD|> Task .*FAILED|\* What|Execution failed)|What went wrong|FAILED$|tests completed" /tmp/g.log | sed "s#file:///work/##" > /tmp/g.err
echo "errors: $(grep -c "^e: " /tmp/g.err)"; head -${LINES_MAX:-70} /tmp/g.err | cut -c1-330; exit $r' sh "$@"
