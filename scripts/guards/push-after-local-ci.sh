#!/bin/sh
# reads: the shell command as text on stdin
# exits: 0 2
# Blocks (exit 2) a git push from release or a hotfix branch whose pushed tree (the refspec's source, else HEAD; -C honoured) orchestrator-backend/scripts/ci-local.sh has not
# run green: each push re-runs every CI job and each red costs a round. A push landing on release alone also passes on
# ci-local.sh push's record; a hotfix needs the argument-free one.
cmd=$(cat)
scan=$(printf '%s\n' "$cmd" | perl -0pe 's/"[^"]*"//g; s/\x27[^\x27]*\x27//g')
printf '%s' "$scan" | grep -Eq '(^|[;&|(])[^;&|()]*(^|[[:space:]])git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push([[:space:]]|$)' || exit 0
branch=$(git rev-parse --abbrev-ref HEAD 2>/dev/null)
case "$branch $scan" in
  release* | hotfix/* | *" release"* | *:release* | *hotfix/*) ;;
  *) exit 0 ;;
esac
# A push naming its refspecs is guarded only when one of them lands on release, a hotfix branch or the checked-out branch.
refs=$(printf '%s' "$scan" | sed -nE 's/.*git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push[[:space:]]+([^;&|]*).*/\2/p' \
  | tr -s '[:space:]' '\n' | grep -v '^-' | tail -n +2)
scoped=1
[ "$branch" = release ] || [ -n "$refs" ] || scoped=0
if [ -n "$refs" ]; then
  shared=0
  for ref in $refs; do
    dst=${ref##*:}; dst=${dst#+}; dst=${dst#refs/heads/}
    case "$dst" in HEAD) dst=$branch ;; esac
    case "$dst" in release | hotfix/* | "$branch") shared=1; [ "$dst" = release ] || scoped=0 ;; esac
  done
  [ "$shared" = 1 ] || exit 0
fi
dir=$(printf '%s' "$scan" | sed -nE 's/.*git[[:space:]]+-C[[:space:]]+([^[:space:]]+)[[:space:]]+push.*/\1/p')
src=$(printf '%s' "$scan" | sed -nE 's/.*[[:space:]]\+?([^[:space:]:+]+):(refs\/heads\/)?(release|hotfix\/[^[:space:]]+)([[:space:]].*)?$/\1/p')
common=$(git -C "${dir:-.}" rev-parse --git-common-dir)
tree=$(git -C "${dir:-.}" rev-parse "${src:-HEAD}^{tree}" 2>/dev/null)
[ -n "$tree" ] && [ "$(cat "$common/ci-local.ok" 2>/dev/null)" = "$tree" ] && exit 0
[ -n "$tree" ] && [ "$scoped" = 1 ] && [ "$(cat "$common/ci-local.push.ok" 2>/dev/null)" = "$tree" ] && exit 0
echo "Refused: HEAD's tree has no local CI green. Fix every red job of the last run, run orchestrator-backend/scripts/ci-local.sh (push, for release alone; in the background), commit exactly what it tested, then push once." >&2
exit 2
