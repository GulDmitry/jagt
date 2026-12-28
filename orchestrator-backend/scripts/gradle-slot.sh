#!/bin/bash
# Runs a command once one of N Gradle slots is free, so concurrent Gradle runs on one machine stay capped.
# A slot whose holder died is reclaimed; a call nested under a held slot runs at once, so a wrapper never holds two.
# One run per Gradle build: a second call to a build a live slot holds is refused, naming the holder's pid, as two
# runs rewrite the same build directories; another build in the same git tree takes a free slot.
# A slotted run takes 0.3 of the cores in JUnit threads (`testFactor`, read by jagt.parallel-tests.gradle), measured as no slower
# alone and faster beside others than 1; the pace sets the slot count, since memory, not cores, ends it (docs/development.md).
# A slotted run starts at most 2 Gradle worker JVMs at once (`org.gradle.workers.max`): 8 lint workers held 3.9 GB, 2 held 1.3 GB in
# the same wall time (docs/development.md).
# Usage: gradle-slot.sh <command...>
# Env:   GRADLE_PACE=turbo (4 slots and `-Pquick`: no properties, coverage or mutants; any other value 3 slots),
#        GRADLE_SLOTS (overrides the pace's count),
#        GRADLE_SLOT_WAIT=1800 (seconds), GRADLE_SLOT_POLL=5 (seconds), GRADLE_SLOT_DIR=/tmp/gradle-slots,
#        ORG_GRADLE_PROJECT_testFactor=0.3, GRADLE_WORKERS=2 (a `-Dorg.gradle.workers.max` already in GRADLE_OPTS wins)
# Exit:  the command's own, 75 when no slot freed within the wait, 76 when the tree already has a run.
# exits: 0 75 76
set -u
[ -n "${GRADLE_SLOT_HELD:-}" ] && exec "$@"
case "${GRADLE_PACE:-}" in
  turbo) pace_slots=4; export ORG_GRADLE_PROJECT_quick="${ORG_GRADLE_PROJECT_quick:-true}" ;;
  *) pace_slots=3 ;;
esac
slots=${GRADLE_SLOTS:-$pace_slots}
export ORG_GRADLE_PROJECT_testFactor="${ORG_GRADLE_PROJECT_testFactor:-0.3}"
case "${GRADLE_OPTS:-}" in
  *org.gradle.workers.max*) ;;
  *) export GRADLE_OPTS="${GRADLE_OPTS:-} -Dorg.gradle.workers.max=${GRADLE_WORKERS:-2}" ;;
esac
wait_max=${GRADLE_SLOT_WAIT:-1800}
poll=${GRADLE_SLOT_POLL:-5}
dir=${GRADLE_SLOT_DIR:-/tmp/gradle-slots}
mkdir -p "$dir"
# The lock is per Gradle build: the nearest settings.gradle above the directory the command runs in (its -p
# directory, or the directory a leading `cd` of `bash -c` enters), else the git top; two builds of one tree run at once.
build=$(pwd -P)
prev=
for arg in "$@"; do
  [ "$prev" = -p ] && build=$(cd "$arg" 2>/dev/null && pwd -P || echo "$build")
  prev=$arg
done
if [ "${1:-}" = bash ] && [ "${2:-}" = -c ]; then
  entered=$(printf '%s' "${3:-}" | sed -n 's/^cd \([^ &;]*\).*/\1/p')
  [ -n "$entered" ] && build=$(cd "$entered" 2>/dev/null && pwd -P || echo "$build")
fi
tree=
while [ "$build" != / ]; do
  [ -f "$build/settings.gradle" ] && { tree=$build; break; }
  build=$(dirname "$build")
done
[ -n "$tree" ] || tree=$(git rev-parse --show-toplevel 2>/dev/null || pwd -P)
start=$(date +%s)
while :; do
  for i in $(seq 1 "$slots"); do
    pid=$(cat "$dir/$i/pid" 2>/dev/null)
    if [ -n "$pid" ] && ! kill -0 "$pid" 2>/dev/null; then rm -rf "${dir:?}/$i"; fi
    if [ "$(cat "$dir/$i/tree" 2>/dev/null)" = "$tree" ]; then
      echo "gradle-slot: $tree already has a Gradle run (pid $(cat "$dir/$i/pid" 2>/dev/null)); end it first" >&2
      exit 76
    fi
  done
  for i in $(seq 1 "$slots"); do
    lock="$dir/$i"
    if mkdir "$lock" 2>/dev/null; then
      echo $$ > "$lock/pid"
      echo "$tree" > "$lock/tree"
      trap 'rm -rf "$lock"' EXIT INT TERM
      echo "gradle-slot: slot $i" >&2
      ran=$(date +%s)
      GRADLE_SLOT_HELD=$i "$@"
      code=$?
      echo "gradle-slot: slot $i waited $(( ran - start ))s ran $(( $(date +%s) - ran ))s exit $code" >&2
      exit $code
    fi
  done
  if (( $(date +%s) - start >= wait_max )); then
    echo "gradle-slot: no slot free after ${wait_max}s" >&2
    exit 75
  fi
  [ -n "${announced:-}" ] || echo "gradle-slot: waiting for a free slot (up to ${wait_max}s)" >&2
  announced=1
  sleep "$poll"
done
