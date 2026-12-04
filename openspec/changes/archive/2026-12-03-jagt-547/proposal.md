## Why

A session at REVIEW_PENDING held an untaken review round, ended its turn with an `OPEN QUESTIONS` line and reported nothing asking;
the guard checked only statuses where the move is the agent's, so the board never heard the question.

## What Changes

- The open-questions turn-end refusal also holds while the task has an untaken review round, at any status.
- Without an untaken round the verdict is unchanged.
