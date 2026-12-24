## Why

An agent's mistake is fixed in the system. Three manual skills each read one source; no job reads the records across sources.
Decision 0337 adds the refine role; this change is its first step: the role, its settings and the collection of what the records say.

## What Changes

- `roles/refine/` holds the role's design, brief and settings; `roles.refine.enabled` turns it on, off by default.
- A job collects the items the stops record holds since its cursor, once per `schedule.intervalHours`, and moves the cursor.
- Later steps classify, cluster and propose; they add to this change.

## Capabilities

### New Capabilities
- `refine`: the scheduled role that turns recurring records into proposed fixes.

### Modified Capabilities
None.

## Impact

`job/refine`, `roles/refine/`, the `roles` and `start-triggers` ceilings, AGENTS.md's list of unasked code-host writes.
