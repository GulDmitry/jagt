#!/bin/sh
# reads: the shell command as text on stdin
# exits: 0 2
# Blocks (exit 2) a write: git commit/push/reset/checkout/apply/..., rm, mv, cp, touch, mkdir, ln, chmod, a redirect,
# tee, sed -i, perl -i, dd of=, curl -o, a Python file write. For a session that only reads.
# The judgement is guard/check/ReviewerReadOnly.
exec "${0%/*}/lib/run.sh" reviewer-read-only "$@"
