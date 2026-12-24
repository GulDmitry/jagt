#!/bin/sh
# reads: the shell command as text on stdin; arguments: names of environment variables holding a pid to protect
# exits: 0 2
# Blocks (exit 2) a call that stops every Gradle daemon, kills java/gradle by name, or stops or removes every container:
# parallel runs in other worktrees share them. A wrapper (timeout, env, VAR=, gradle-slot, nice, sh -c) hides none of it.
# Also blocks kill/pkill/killall aimed at $PPID or at a variable named in an argument.
# A numeric pid or one's own background job stays allowed. Quoted text and heredoc bodies are not the command.
cmd=$(cat)
scan=$cmd
if ! printf '%s' "$cmd" | grep -Eq '(^|[;&|([:space:]])((ba|z)?sh[[:space:]]+-[a-z]*c|ev[a]l)[[:space:]]'; then
  scan=$(printf '%s\n' "$cmd" | awk '
    end != "" { if ($0 == end) end = ""; next }
    match($0, /<<-?[[:space:]]*["\047]?[A-Za-z_]+/) {
      t = substr($0, RSTART, RLENGTH); gsub(/<<-?[[:space:]]*["\047]?/, "", t); end = t; $0 = substr($0, 1, RSTART - 1)
    }
    { print }' | perl -0pe 's/"([^"]*\$[^"]*)"/$1/g; s/"[^"]*"//g; s/\x27[^\x27]*\x27//g')
fi
dk='docker([[:space:]]+container)?[[:space:]]+'
if printf '%s' "$scan" | grep -Ev -- '--filter' | grep -Eq "${dk}(ps|ls)[^;&]*[|][^;&]*xargs[^;&]*${dk}(kill|stop|rm|pause)|${dk}(kill|stop|rm|pause)[^;&|]*(\\\$\\(|\`)[[:space:]]*${dk}(ps|ls)|docker[[:space:]]+(system|container)[[:space:]]+prune"; then
  echo "Refused: this stops or removes every container on the machine, other runs included. Name your own containers, or select them with docker ps --filter." >&2
  exit 2
fi
names=PPID
for n in "$@"; do names="$names|$n"; done
violation=$(printf '%s\n' "$scan" | tr '()' ';;' | awk -v names="$names" '
  function check(seg,   n, t, i, w, c, rest, k) {
    gsub(/^[[:space:]{]+/, "", seg)
    n = split(seg, t, /[[:space:]]+/); i = 1
    while (i <= n) {
      w = t[i]; sub(/^.*\//, "", w)
      if (w ~ /^(eval|sudo|exec|nohup|command|time|then|do|else|gradle-slot|nice|setsid)$/ || t[i] ~ /^[A-Za-z_][A-Za-z0-9_]*=/ || w == "") i++
      else if (w == "timeout") { i++; while (t[i] ~ /^-/) { i += (t[i] ~ /^-[ks]$/) ? 2 : 1 }; i++ }
      else if (w == "env") { i++; while (i <= n && (t[i] ~ /^-/ || t[i] ~ /=/)) i += (t[i] == "-u") ? 2 : 1 }
      else break
    }
    c = t[i]; sub(/^.*\//, "", c)
    if (c ~ /^(gradlew|gradle|gradlew\.bat)$/) {
      for (k = i + 1; k <= n; k++) if (t[k] == "--stop") { print "shared"; exit }
      return
    }
    if (c !~ /^(kill|pkill|killall)$/) return
    rest = ""
    for (k = i + 1; k <= n; k++) rest = rest " " t[k]
    if (c != "kill" && rest ~ /gradle|java|GradleDaemon/) { print "shared"; exit }
    if (rest ~ ("(^|[^A-Za-z_])\\$[{]?(" names ")([^A-Za-z0-9_]|$)")) { print "kill"; exit }
  }
  { m = split($0, segs, /[;&|`"\047]/); for (j = 1; j <= m; j++) check(segs[j]) }')
if [ "$violation" = shared ]; then
  echo "Refused: this stops every Gradle daemon or java process on the machine, other runs included. Stop only your own run: kill the pid of its gradlew client; the daemon then cancels that build alone." >&2
  exit 2
fi
if [ "$violation" = kill ]; then
  echo "Refused: this signals the session that runs it ($names). Stop only a process you started: kill <numeric pid>." >&2
  exit 2
fi
exit 0
