## Why

The hand-back read asked `WorktreeChanges` two yes/no questions (`holdsWork`, `anyUncommitted`) and met an unreadable repository inside the answer. Each must read the snapshot and decide `Unreadable` by name.

## What Changes

- `NothingToShip` and `UncommittedWork` read the snapshot; `HandBack` and `TurnTree` use them.
- `WorktreeChanges` loses `holdsWork`, `uncommitted` and `anyUncommitted`; fitness row `repo-change-reader` keeps it so.
- Behaviour is unchanged: an unreadable repository still counts as holding work for "nothing to ship" and as clean for the uncommitted-diff check.

## Capabilities

### Modified Capabilities

- `git`: a hand-back meets an unreadable repository by name.
