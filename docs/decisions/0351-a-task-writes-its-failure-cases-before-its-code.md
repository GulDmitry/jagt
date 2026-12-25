# 0351 — A task writes its failure cases before its code

[← decisions](README.md) · rule: [`defect-investigation`](../defect-investigation.md)
· on [0308](0308-a-repeat-fix-of-a-class-closes-it-by-structure.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-25, decided by the owner.

## Context

- 61 % of the fixes with a `Case` trailer add a rule the spec never stated (architecture register, read 2026-12-22).
- A scenario written after the defect pins the case seen; the failure cases a task can meet are known while it is planned.
- `task-ready.sh --start` already refuses a start without `Spec`, `Arch` and, for a bug, `Cause` and `Plan`.

## Decision

- **A feature, enhancement or bug starts only with a `Failures:` field** in its description: at least one WHEN/THEN failure scenario
  and the spec requirement it lands in, `openspec/specs/<capability>/spec.md#<Requirement>`.
- **The gate is `task-ready.sh --start`**, where the start already checks the analysis (0285): one place, every path that starts a task.
- **The check reads the shape**, not the requirement: the requirement may be one the task adds.
- **A task already In Progress is not held to it**; a chore, doc or untyped task needs none.
- **What it replaces**: scenarios written after the first fix of a class.

## Rejected

- Resolving the requirement against the spec: a task that adds the requirement would never start.
- A check at the commit: the cases are wanted before the code, so the start is the gate.
- A free-text `Failures` line: without WHEN/THEN and a requirement it names no case a test can pin.

## Reopen when

- Fewer than half of the fixes of started tasks name a `Failures` case in their `Case` trailer: the field is formal and the gate changes.
- The share of fixes that add an unstated spec rule stays over 50 % after two batches.
