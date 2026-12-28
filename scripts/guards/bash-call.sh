#!/bin/sh
# reads: the agent type on the first line, the Bash command after it, on stdin
# exits: 0 1 2
# Judges one Bash call by every Bash guard in one JVM: no-poll-loop, no-shared-kill, no-change-dir-delete,
# no-shell-write-to-tracked, and reviewer-read-only for the agent jagt-reviewer. Exit 2 blocks, every refusal on stderr, one per line.
# Each guard keeps its own script for a call that needs one alone. The judgement is the guard module's BashCall.
exec "${0%/*}/lib/run.sh" bash-call "$@"
