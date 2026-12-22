#!/bin/sh
# reads: the edited file's path and the session transcript's path, tab-separated, on stdin
# exits: 0 2
# Blocks (exit 2) an edit of a file a path-scoped rule covers until the session, or an agent of it, has read the doc
# that rule names, whole: a Read with offset or limit opens the doc, it does not read it. The read-first order of
# AGENTS.md held for every change. An edit outside the tree, a tree with no rules, a file under backlog/ (not code) or
# an unreadable transcript passes.
tab=$(printf '\t')
IFS=$tab read -r file transcript
dir=$(cd "$(dirname "$file")" 2>/dev/null && pwd -P) || exit 0
root=$(git -C "$dir" rev-parse --show-toplevel 2>/dev/null) || exit 0
case $dir in "$root") rel=${file##*/} ;; "$root"/*) rel=${dir#"$root"/}/${file##*/} ;; *) exit 0 ;; esac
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
missing=
while IFS=$tab read -r glob doc; do
  [ -n "$doc" ] || continue
  # shellcheck disable=SC2254 # the glob is a pattern on purpose
  case $rel in $glob) ;; *) continue ;; esac
  case " $missing " in *" $doc "*) continue ;; esac
  grep -Eohs "\{[^{}]*\"file_path\": ?\"[^\"]*/$doc\"[^{}]*\}" "$transcript" "${transcript%.jsonl}"/subagents/*.jsonl |
    grep -Evq '"(offset|limit)"' || missing="$missing $doc"
done <<EOF
$pairs
EOF
[ -z "$missing" ] && exit 0
echo "Refused: a path-scoped rule covers $rel; Read first:$missing (AGENTS.md, Read before you plan or change)." >&2
exit 2
