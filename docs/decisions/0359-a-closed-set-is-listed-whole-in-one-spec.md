# 0359 — A closed set is listed whole in one spec

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md) · on
[0285](0285-a-guarantee-has-one-gate.md), [0162](0162-a-check-holds-for-all-code.md)

## Status

Proposed 2026-12-25 for register row P7, awaiting the owner's acceptance.

## Context

- 61 % of the fixes with a `Case` trailer add a rule no spec stated; 8 of them, in 3 capabilities, name a member of a closed set
  a spec left out (the six `ActionOrigin`, the kinds of an assistant call).
- A scenario per bug records the member after the defect; a list written whole ahead of it records it before.
- Three sets had no whole list in any spec: `AssistantCallKind`, `Trigger` and `StopReason`.

## Decision

- **Row `spec-names-every-member` (max 0)**: when a spec names three or more constants of an enum, one spec names every constant of it.
  A constant counts as named by its own name, or written as words (`FRESH_STARTS`, `fresh starts`).
- **The whole list sits where the concept lives**: `unpriced-cost` for the call kinds, `task-stops` for the triggers and reasons.
- A fix of this class adds the member to that list, never a scenario beside it.

## Rejected

- Naming the enum type as the trigger: a spec mentioning `TaskStatus` in passing then owes all its statuses
  (61 findings on 2026-12-25, mostly slices of `TaskStatus` and `Trigger`).
- Requiring every spec naming a member to list the rest: a spec on one slice of a set lists only that slice.

## Reopen when

- A fix of the class lands for a set with fewer than three members named, or for a set that is no enum.
