## Why

The replies report showed two blocks of a request as drafts waiting for a ship, and held the task for a human. The
reviewer had already resolved both threads, and each block had no reply to post.

## What Changes

- A block is pending unless the code host reports its note's thread resolved, or it has no reply to post.
- A file with no pending block is spent: the task is not held for a human, and the replies report prints it under its
  spent header.
- A host that cannot say leaves a block pending.

## Capabilities

### New Capabilities

### Modified Capabilities

- `review`: a resolved thread, or a block with nothing to post, is no pending draft.
