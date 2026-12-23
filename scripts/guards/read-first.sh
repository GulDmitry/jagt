#!/bin/sh
# reads: the edited file's path and the session transcript's path, tab-separated, on stdin
# exits: 0 2
# Blocks (exit 2) an edit of a file a path-scoped rule covers until the session, or an agent of it, has read the doc
# that rule names, whole: a Read with offset or limit opens the doc, it does not read it. Only the edited file's own
# tree counts: a worktree's copy for an edit in that worktree, never another tree's copy. The read-first order of
# AGENTS.md held for every change. An edit outside the tree, a tree with no rules, a file under backlog/ (not code) or
# an unreadable transcript passes. It reads only the session's own transcripts, and only their bytes added since its
# last check, keeping the whole reads in an index under $TMPDIR: an edit costs the same whatever a transcript weighs.
tab=$(printf '\t')
IFS=$tab read -r file transcript
case $file in */*) fileDir=${file%/*} ;; *) fileDir=. ;; esac
dirs=$(cd "$fileDir" 2>/dev/null && { pwd -P; pwd; }) || exit 0
dir=${dirs%%"
"*}
logical=${dirs#*"
"}
root=$dir
while [ ! -e "$root/.git" ]; do
  [ -n "$root" ] || exit 0
  root=${root%/*}
done
root=${root:-/}
case $dir in "$root") rel=${file##*/} ;; "$root"/*) rel=${dir#"$root"/}/${file##*/} ;; *) exit 0 ;; esac
logical=${logical%"${dir#"$root"}"}
case $rel in backlog/*) exit 0 ;; esac
[ -r "$transcript" ] || exit 0
set -- "$root"/.claude/rules/*.md
[ -e "$1" ] || exit 0
pairs=$(awk '
  FNR == 1 { n = 0; doc = ""; delete globs; g = 0 }
  /^---$/ { n++; next }
  n == 1 && /^  - / { sub(/^  - "?/, ""); sub(/"$/, ""); globs[++g] = $0; next }
  n >= 2 && doc == "" && match($0, /\]\(\.\.\/\.\.\/[^)#]+/) {
    doc = substr($0, RSTART + 8, RLENGTH - 8)
    for (i = 1; i <= g; i++) print globs[i] "\t" doc
  }' "$@")
state="${TMPDIR:-/tmp}/jagt-read-first-${USER:-user}"
sessionKey=${transcript##*/}
offsets="$state/$sessionKey.offsets"
reads="$state/$sessionKey.reads"
nl='
'
offsetOf() {
  off=0
  [ -r "$offsets" ] || return 0
  while IFS=$tab read -r o s; do
    [ "$s" = "$1" ] && off=$o
  done <"$offsets"
}
# Appends the whole reads of the lines added to one transcript since its recorded offset; a line still being written
# waits for the next check, so only a complete line moves the offset.
indexChunk() {
  src=$1
  size=$2
  chunk="$state/$sessionKey.chunk.$$"
  tail -c +$((off + 1)) "$src" >"$chunk"
  lastByte=$(tail -c 1 "$chunk"; echo x)
  consumed=$size
  [ "$lastByte" = "$nl"x ] || consumed=$((size - $(tail -n 1 "$chunk" | wc -c)))
  grep -aF '"file_path"' "$chunk" | grep -Eoas '\{[^{}]*"file_path": ?"[^"]*"[^{}]*\}' |
    sed -n '/"offset"/d; /"limit"/d; s/.*"file_path": \{0,1\}"//; s/".*//p' >>"$reads"
  rm -f "$chunk"
}
indexed=
indexNewReads() {
  indexed=1
  [ -d "$state" ] || mkdir -p "$state" 2>/dev/null
  sizes=$(wc -c "$transcript" "${transcript%.jsonl}"/subagents/*.jsonl 2>/dev/null)
  next=
  moved=
  while read -r size src; do
    [ "$src" = total ] && continue
    offsetOf "$src"
    if [ "$off" -gt "$size" ]; then : >"$reads"; off=0; fi
    consumed=$off
    if [ "$size" -gt "$off" ]; then indexChunk "$src" "$size"; moved=1; fi
    next="$next$consumed$tab$src$nl"
  done <<EOF
$sizes
EOF
  [ -z "$moved" ] || printf '%s' "$next" >"$offsets"
}
wholeRead() {
  [ -n "$indexed" ] || indexNewReads
  [ -r "$reads" ] || return 1
  while IFS= read -r path; do
    case $path in */"$1") ;; *) continue ;; esac
    [ "$path" = "$root/$1" ] || [ "$path" = "$logical/$1" ] || [ "$path" -ef "$root/$1" ] && return 0
  done <"$reads"
  return 1
}
missing=
while IFS=$tab read -r glob doc; do
  [ -n "$doc" ] || continue
  # shellcheck disable=SC2254 # the glob is a pattern on purpose
  case $rel in $glob) ;; *) continue ;; esac
  case " $missing " in *" $doc "*) continue ;; esac
  wholeRead "$doc" || missing="$missing $doc"
done <<EOF
$pairs
EOF
[ -z "$missing" ] && exit 0
echo "Refused: a path-scoped rule covers $rel; Read first:$missing (AGENTS.md, Read before you plan or change)." >&2
exit 2
