## Why

Reconcile, the ship content, the hostless ship and the tracker close each asked `WorktreeChanges` a boolean and met an unreadable repository as true, as false or as empty. Each must read the snapshot and decide `Unreadable` by name.

## What Changes

- `NewToShip` reads the snapshot once and answers whether a task owes a ship; an unreadable repository counts as owing.
- The tracker close reads the snapshot and holds back naming an unreadable repository.

## Capabilities

### Modified Capabilities

- `git`: a job meets an unreadable repository by name.
