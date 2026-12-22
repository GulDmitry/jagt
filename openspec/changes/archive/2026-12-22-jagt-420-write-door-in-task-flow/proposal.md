## Why

Decision 0260 reopens when a defect passes model and simulation, and only a violation seen in production shows that; S1 and S5 were test assertions alone.

## What Changes

- The reducer's write door checks S1 and S5 on every move; a step breaking one logs `reducer invariant broken` at ERROR naming the move and marks the board's head.
- The write stands: the check never throws.
- Two requirements rewrap to keep `task-flow` at its 200-line ceiling, no promise changed.

## Capabilities

### Modified Capabilities

- `task-flow`: the unclassified-move requirement covers the broken write invariant.

### New Capabilities

None.
