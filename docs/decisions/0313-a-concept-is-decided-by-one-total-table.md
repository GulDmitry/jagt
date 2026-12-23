# 0313 — A concept is decided by one total table

[← decisions](README.md) · rule: [`principles`](../../openspec/specs/principles/spec.md) ·
on [0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md),
[0261](0261-a-read-carries-its-generation-and-every-fault-meets-every-step.md),
[0264](0264-a-move-has-a-declared-class-in-every-state.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-23. Proposal 6 of the whole-project review (JAGT-850).

## Context

- The concepts held by a total table take no fixes: the chart (status by move, 0264) and fault by step (0261) have
  had none since 2026-12-10.
- The concepts decided in several places keep taking them: legal replies in four places (about 55 fixes), a stop and
  its ending in 15 callers (about 37), the deploy verdict (about 25).
- 88 of 145 fixes with a `Case` trailer added a rule nobody had written: a pair no place decided.
- Read 2026-12-23, main sources: 43 `default ->` arms (core 19, usecase 12, adapter 6, surface 6).
  A `default` arm answers a pair nobody wrote, silently.

## Decision

- **A concept over a closed domain has one table and one owner class**: a `switch` expression over a sealed type or
  an enum with no `default` arm, or an `EnumMap` its `*Model` test enumerates whole (0280).
  - The compiler fails a `switch` that misses a value; a new value of the domain fails until its row is written.
  - Every pair has a row, each with its outcome and its why; "ignored" is an outcome and is written.
- **A second place deciding the same pair is deleted**: it asks the owner.
- **The owners are named once**, as a map in `TableOwnersFitness` (the fitness engine has no custom row key):
  status by move (`TaskChart`, `MoveClasses`, `Resolving`), fault by step (`StepPolicy`, `Budgets`, `Reconciler`,
  `Stored`), stop kind by ending (`ConflictEnding`), reply by case (the reply set of 0291), session sign by phase
  ([0316](0316-session-liveness-is-one-value-derived-from-signs.md)), stop kind by who may be asked
  ([0314](0314-a-master-rule-with-an-outcome-is-a-typed-reply-field.md)).
- **Hard check**, two rows, each a ratchet at today's count that only falls:
  - `default-arms`: a scan of `default ->` in main; 43, to the arms over an open domain (a string, a number), each
    named in the row's `except`; a `case null` arm without `default` is an accepted scan limit.
  - `table-owners`: a main class not the owner that switches on or maps from an owned type, an enum by its labels.
- A requirement is written per concept ahead of its defects: the spec names the table, a scenario names a row.
- Cost: two rows, about 6 tables named, the second deciders of stops and replies folded in; one day in four steps.

## Rejected

- A scenario per defect: 61 % of fixes were gaps; the next pair is unwritten again.
- A rules engine or a decision-table library: the compiler checks a sealed `switch` whole; a library adds a format.
- A wider chart: a table that is not a status move does not belong in it (0260).

## Reopen when

- A fix adds a pair to an owned table that its domain type did not force.
- A concept needs a third dimension: it becomes two tables or a record key, never a `default`.
