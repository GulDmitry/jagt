## Why

A ticket whose design is approved still waited for a plan gate: autoplan and an outside opener close it for every task.

## What Changes

- `projects.<p>.approvedDesign`, a regular expression, unset by default.
- A task whose ticket carries a label matching it starts with its plan gate open.
- Startup refuses a pattern that does not compile.

## Capabilities

### Modified Capabilities

- `task-start`: Plan first is a gate jagt holds.
