## Why
A session reads a whole build or lint log and re-reads its always-loaded rule file on later calls, each re-sent with its whole context.

## What Changes
- Rule 14 of the session brief: build and lint output reach the session quiet or summarised in the run's own call, never the whole log.
- Rule 14 of the session brief: the always-loaded rule file is never re-read.

## Impact
- `roles/session/brief.md.dist` rule 14
- `roles/session/eval` cases 10 and 11
