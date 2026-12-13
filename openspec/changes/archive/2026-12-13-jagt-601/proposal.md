## Why

A found bug was fixed before its cause, the guarantee it broke and its plan were written, and a task could name a decision no spec links.

## What Changes

- A bug task holds `Broken` beside `Written`, `Uncaught`, `Unseen` and `Prevents`, and is created at priority high at least.
- A bug task is not started before its notes hold `Cause:` and `Plan:`.
- A task's `Spec` names a spec requirement, or a decision a spec links.

## Capabilities

### New Capabilities

### Modified Capabilities

- `spec-changes`: a defect is planned before it is fixed; a task's Spec is linked from a spec.
