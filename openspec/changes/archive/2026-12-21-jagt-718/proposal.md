## Why

A Master read marked its answer unusable when a read was refused or a tracker field was not returned, and the question went to the human.
Refused reads were `grep`, `cat`, `ls` and `git ls-tree`, each replaceable by another read; acceptance criteria sat in a custom tracker field.

## What Changes

- The headless review run may run read-only shell reads in the task's worktree; their writing forms stay refused.
- A read the fence refuses, or one another read replaced, is never a failure; `review_replies.md` is fenced.
- `tracker.criteriaField` names the tracker field holding acceptance criteria; the ticket read and the Master's prompts name it.

## Capabilities

### Modified Capabilities

- `agent-seams`: a read refused by the fence is no failure; the ticket read names the criteria field.
