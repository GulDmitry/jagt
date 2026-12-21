## Why

The Master answering a session's question returned undecided because jagt refused reads outside the task's worktrees, so the question waited for the human.

## What Changes

- The answer prompt and the Master brief name the task's worktrees as the only code the Master reads.
- A refused read is never by itself a ground to stay undecided; the Master answers from what it read and names what it could not read.

## Capabilities

### Modified Capabilities

- `master`: a refused read does not leave an answer undecided.
