#!/bin/sh
# reads: a guard's name and its arguments; the call's text on stdin
# exits: 0 1 2
# Runs the Java guard of that name (the guard module's GuardMain) and exits as it does: 2 blocks with its reason on
# stderr, 0 passes. 1 means the guard could not run, or the reader is not built: the call is not stopped, so the
# build command that makes it is never blocked, and the user reads why.
# The classes are this tree's build, else the main checkout's: a worktree runs the guard before it has built.
classes=orchestrator-backend/guard/build/classes/java/main
guard() {
  base=$1
  shift
  exec java -Xshare:auto -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:-UsePerfData \
    -cp "$base/$classes:$base/orchestrator-backend/guard/build/resources/main" \
    dev.jagt.orchestrator.guard.GuardMain "${TMPDIR:-/tmp}/jagt-read-first-${USER:-user}" "$@"
}
case $0 in
  /*) tree=${0%/*}/../../.. ;;
  *) tree=$PWD/${0%/*}/../../.. ;;
esac
if [ -d "$tree/$classes" ]; then
  root=$tree
else
  root=$(git -C "$tree" rev-parse --path-format=absolute --git-common-dir 2>/dev/null)/..
fi
if [ -d "$root/$classes" ]; then
  guard "$root" "$@"
fi
echo "guard reader not built, the call was not checked: run ./gradlew -q :guard:classes in orchestrator-backend" >&2
exit 1
