## Why
`orphanscan` warned at each start about worktree paths holding only build output and tool state, written after the checkout was removed.

## What Changes
- A worktree path with no checkout and no copied secret is a husk and deleted, whatever it holds.

## Impact
- `WorktreeOrphanScanner`
