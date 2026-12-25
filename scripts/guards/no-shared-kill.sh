#!/bin/sh
# reads: the shell command as text on stdin; arguments: names of environment variables holding a pid to protect
# exits: 0 2
# Blocks (exit 2) a call that stops every Gradle daemon, kills java/gradle by name, or stops or removes every container:
# parallel runs in other worktrees share them. A wrapper (timeout, env, VAR=, gradle-slot, nice, sh -c) hides none of it.
# Also blocks kill/pkill/killall aimed at $PPID or at a variable named in an argument.
# A numeric pid or one's own background job stays allowed. Quoted text and heredoc bodies are not the command.
# The judgement is guard/check/NoSharedKill.
exec "${0%/*}/lib/run.sh" no-shared-kill "$@"
