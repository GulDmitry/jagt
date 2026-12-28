## Why

A session can weaken a check by editing the files that hold it: CI config, lint and test config, a quarantine list, an owners file. `humanPaths` stops only the Master's ship.

## What Changes

- `projects.<p>.protectedPaths` lists globs, empty by default, of repository paths no session of the project edits.
- The tool gate refuses a session's file write to one.
- A hand-back whose diff changes one stops the task as `PROTECTED_PATH`; a human's lift clears it.
