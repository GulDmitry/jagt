## Why

Two transcripts showed the read-first guard misjudging: its refusal named a relative doc, so an agent read the checkout's copy and edited in a worktree; an Edit or Write input counted as a read.

## What Changes

- The refusal names the doc by its absolute path in the edited file's tree.
- Only a Read tool call counts as a read.
