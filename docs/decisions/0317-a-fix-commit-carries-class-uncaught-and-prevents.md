# 0317 — A fix commit carries Class, Uncaught and Prevents

[← decisions](README.md) · rule: [`spec-changes`](../../openspec/specs/spec-changes/spec.md) · amends
[0308](0308-a-repeat-fix-of-a-class-closes-it-by-structure.md) · on [0162](0162-a-check-holds-for-all-code.md),
[0285](0285-a-guarantee-has-one-gate.md) · see [`defect-investigation`](../defect-investigation.md)

## Status

Accepted 2026-12-23. Amends 0308: its checkers read three postmortem trailers, not nine.

## Context

- A `Defect-family` commit carried `Written`, `Uncaught`, `Unseen`, `Kind`, `Holds`, `Prevents`, `Spec` and `Class`; each cost a turn.
- Only `Class` (the 14-day window), `Uncaught` (the layer) and `Prevents` (the structure of a repeat) feed the register and the repeat rule.
- The other five steer nothing: no check reads their text, and the task already holds `Spec`, `Kind` and `Holds`.

## Decision

- A `Defect-family` commit needs `Class`, `Uncaught` and `Prevents`, each non-empty, and `Case` as before.
- `Written`, `Unseen`, `Kind`, `Holds` and `Spec` are not required and not checked; a commit may still carry them.
- The repeat rule of 0308 is unchanged: a `Written` trailer, when present, still marks a repeat of a fix.
- `Uncaught` starts with one of the six layers, as 0308 says.
- One text, two checkers: `harness/guards/fix-trailers.sh` and `FixedBugCommitsTest` ask the same three (0162).
  The refusal names the missing trailer.
- A bug task's description fields are unchanged.

## Rejected

- Keeping the five as optional prompts in the template: a trailer nothing reads is a turn spent for nothing.

## Reopen when

- A defect review finds a repeat fix whose cause `Written`, `Unseen` or `Spec` would have shown.
