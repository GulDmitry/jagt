## Why

A ship of a task jagt had deployed was refused as stacked on `dev`: the deploy merge put the task's own commits on the deploy branch, and the check read them as a foreign base.

## What Changes

- Commits up to a tip jagt's deploy merged (the second parent of a recorded deploy merge) are the task's own on any branch, so a ship after a deploy relays the review fix.
- A branch holding a commit that is no commit of the task up to its deployed tip stays refused.
