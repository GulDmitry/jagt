## Why

The git spec names `TaskState.baseBranch`, a component that moved to `Ticket`, so SpecSymbolsTest fails.

## What Changes

- The deploy requirement names `Ticket.baseBranch`, where the per-task base branch is held today.

## Capabilities

### Modified Capabilities

- `git`: a symbol reference in the deploy requirement follows its component.
