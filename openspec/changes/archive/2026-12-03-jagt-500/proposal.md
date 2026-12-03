## Why

Tasks share no store of build facts: a gap one session met stopped the next, and a defect seen beside the ticket stayed.

## What Changes

- The session brief's `context` rules: a gap stopping the build or checks in a worktree is fixed at its cause.
- A small fix in a file the ticket changes is allowed; each side change is named in `task_notes.md` and the request.
- The Master's `unasked scope` pattern passes a named side change and still stops an unnamed or outlying one.
