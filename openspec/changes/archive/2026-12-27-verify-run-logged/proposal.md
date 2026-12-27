## Why

A green `verifyCommand` run logged nothing and a red one had no duration: a pod saw 3.5 to 8 minutes of `VERIFYING` with no line.

## What Changes

- `VerifyCommand` runs the command and logs `verification ran` with `project`, `cmd`, `exit` and `tookMs` for every run.
- Log key `tookMs` (a number of milliseconds) joins the vocabulary.
- Requirement `A hand-back waits at VERIFYING` of `task-flow` states it.
