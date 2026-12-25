#!/bin/sh
# reads: the shell command as text on stdin
# exits: 0 2
# Blocks (exit 2) a Bash call that writes a file the repository tracks: a redirect or tee onto it, sed -i or perl -pi on it,
# cp or mv onto it, python open(..., 'w') naming it, a path held in a variable the call assigned. Edit and Write are the
# writers, so the read-first guard sees the change. An untracked target (scratchpad, /tmp, build/) passes.
# The judgement is guard/check/NoShellWriteToTracked.
exec "${0%/*}/lib/run.sh" no-shell-write-to-tracked "$@"
