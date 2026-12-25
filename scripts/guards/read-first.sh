#!/bin/sh
# reads: the edited file's path and the session transcript's path, tab-separated, on stdin
# exits: 0 2
# Blocks (exit 2) an edit of a file a path-scoped rule covers until the session, or an agent of it, has read the doc
# that rule names, whole: a Read with offset or limit opens the doc, it does not read it. Only the edited file's own
# tree counts: a read of the doc in that tree passes, whichever path spelled it; another tree's copy does not.
# An edit outside the tree, a tree with no rules, a file under backlog/ (not code) or an unreadable transcript passes.
# The judgement is guard/check/ReadFirst; it scans only the bytes a transcript gained since its last check.
exec "${0%/*}/lib/run.sh" read-first "$@"
