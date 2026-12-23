# 0308 — A repeat fix of a class closes it by structure

[← decisions](README.md) · rule: [`spec-changes`](../../openspec/specs/spec-changes/spec.md) · on [0162](0162-a-check-holds-for-all-code.md),
[0285](0285-a-guarantee-has-one-gate.md) · see [`defect-investigation`](../defect-investigation.md)

## Status

Accepted 2026-12-23. Applies from this record's commit date on, never retroactively.
Amended by [0317](0317-a-fix-commit-carries-class-uncaught-and-prevents.md): its checkers read three postmortem trailers.

## Context

- The defect record of 2026-12-22 (architecture register P9) holds 155 `Prevents` trailers: 119 name a test, 24 a structure.
- 49 of 161 fixes repair an earlier fix; 797 of 1075 re-fix pairs fall within 3 days.
- A test pins the case seen; the next case of the same class passes it. Only a fitness row, a rule test or a type closes a class.
- `Uncaught` is a free line today: its layer is read by a person, so a misspelt layer passes.

## Decision

- A `Defect-family` commit is a repeat when its `Class` was fixed within the last 14 days, or its `Written` sha is itself a fix.
- A repeat names in `Prevents` a fitness row, a rule test or a type. A scenario, a guard line or an ordinary test alone is refused.
- The exit: the class's row in the register is open with a proposal; the commit says so in `Prevents` and names the row.
- `Uncaught` starts with one of the six layers of `defect-investigation`; any other word is refused.
- One rule, two checkers: `harness/guards/fix-trailers.sh` and `FixedBugCommitsTest` read the same text (0162).
  The refusal names the structural options.
- The 14 days are measured from commit dates in git, never from a stored list.

## Rejected

- A rule for every fix: a first fix of a class is rightly a test, and a blanket rule trades a fact for a check.
- A longer window than 14 days: the re-fix pairs sit within 3 days, so a longer window gains little and refuses more.
- Prose in `defect-investigation` alone: it does not stop the commit (0285 asks one gate).

## Reopen when

- Fewer than half of the repeats pass by the register exit, or a repeat of a closed class appears: the window or the exit changes.
