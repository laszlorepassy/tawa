#!/bin/sh
# Run inside the tawa-dev container by dev.sh, in the folder of the project. $1 = the command, then its arguments.
command=$1
shift
case $command in
  build) script=build ;;
  windows) script=build_windows ;;
  linux) script=build_linux ;;
  web) script=build_web ;;
  test) script=test ;;
  key) script=make_release_key ;;
  chime) script=make_chime ;;
  publish)
    script=publish
    # From the standard input, so that it is in no file, command line or setting of the container.
    read -r GH_TOKEN || [ -n "$GH_TOKEN" ] || { echo "Not signed in to GitHub: run gh auth login first."; exit 1; }
    GH_TOKEN=$(printf %s "$GH_TOKEN" | tr -d '\r')
    export GH_TOKEN
    exec < /dev/null
    ;;
esac
sh "scripts/$script.sh" "$@"
status=$?
# The container is root; on Linux its files are given to who started it.
if [ -n "$TAWA_OWNER" ]; then
  find . ${TAWA_SIGNING:+"$TAWA_SIGNING"} -path ./.git -prune -o -uid 0 -exec chown -h "$TAWA_OWNER" {} + 2> /dev/null
  chown -R --from=0 "$TAWA_OWNER" .git 2> /dev/null
fi
exit $status
