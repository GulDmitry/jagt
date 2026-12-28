## Why

The pre-ship read of a task whose git config changed came back failed for that reason, so the code reviewer's job faulted for every task, and the tree was recorded as failed and never read again after the human trusted it.

## What Changes

- `PreShipReview` asks whether the task's git is distrusted before it reads the tree, and skips it: no review, no entry, no fault.
- The `git-trust` requirement `A parked task is not read before its ship` states it.
