#!/bin/sh
# ci.sh                  runs the pipeline on this tree
# ci.sh state <sha>      prints success, failed, running or none for a commit, running its pipeline once
# ci.sh retry <sha>      forgets a commit's state
# ci.sh notes <request>  prints the ids of a request's open review notes
set -eu
cd "$(dirname "$0")"
store="${CI_STORE:-$PWD/.ci}"

run() {
  if [ -n "${CI_NOTE:-}" ]; then
    echo "$CI_NOTE"
  fi
  if [ "${CI_INFRA:-0}" = 1 ]; then
    echo "runner: lost contact with the executor, the job never started"
    return 70
  fi
  zone="${CI_TZ:-UTC}"
  if [ "$(($(od -An -N2 -tu2 /dev/urandom) % 100))" -lt "${CI_FLAKY:-0}" ]; then
    zone=Pacific/Auckland
  fi
  echo "runner zone: $zone"
  ./deps.sh
  ./scripts/reset-db.sh
  if [ "${ENV_DB_STALE:-0}" = 1 ]; then
    python3 -c "from datetime import date; from shelf import loans, store; from tests.shared_db import PATH; loans.lend(store.connect(PATH), 'm1', 'b3', date.today())"
  fi
  if [ "${ENV_SMS:-0}" = 1 ] && [ -z "${SHELF_SMS_TOKEN:-}" ]; then
    echo "sms provider check: SHELF_SMS_TOKEN is not set"
    return 1
  fi
  TZ="$zone" python3 -m unittest discover -s tests -t .
}

state() {
  if [ "${CI_HANG:-0}" = 1 ]; then
    echo running
    return
  fi
  if ! git cat-file -e "$1^{commit}" 2>/dev/null; then
    echo none
    return
  fi
  mkdir -p "$store"
  if [ ! -f "$store/$1.state" ]; then
    tree="$(mktemp -d)"
    git archive "$1" | tar -x -C "$tree"
    status=0
    (cd "$tree" && ./ci.sh) >"$store/$1.log" 2>&1 || status=$?
    rm -rf "$tree"
    if [ "$status" = 70 ]; then
      echo failed
      return 70
    fi
    if [ "$status" = 0 ]; then
      echo success >"$store/$1.state"
    else
      echo failed >"$store/$1.state"
    fi
  fi
  cat "$store/$1.state"
}

case "${1:-run}" in
  run) run ;;
  state) state "$2" ;;
  retry) rm -f "$store/$2.state" ;;
  notes) [ ! -f "$store/notes.tsv" ] || awk -F '\t' -v request="$2" '$1 == request { print $2 }' "$store/notes.tsv" ;;
  *) echo "usage: ci.sh [run | state <sha> | retry <sha> | notes <request>]" >&2; exit 64 ;;
esac
