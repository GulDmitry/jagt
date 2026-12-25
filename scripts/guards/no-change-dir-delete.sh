#!/bin/sh
# reads: the shell command as text on stdin
# exits: 0 2
# Blocks (exit 2) a Bash call that deletes a path under openspec/changes: the only way a change dir leaves is
# `openspec archive <change>`, so an unfolded delta cannot be lost. Any other deletion passes.
# The judgement is guard/check/NoChangeDirDelete.
exec "${0%/*}/lib/run.sh" no-change-dir-delete "$@"
