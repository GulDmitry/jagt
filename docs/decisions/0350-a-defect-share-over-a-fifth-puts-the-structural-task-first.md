# 0350 — A defect share over a fifth puts the structural task first

[← decisions](README.md) · rule: [`defect-investigation`](../defect-investigation.md)
· on [0308](0308-a-repeat-fix-of-a-class-closes-it-by-structure.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-25, decided by the owner.

## Context

- A batch of 636 release commits holds 145 with a `Defect-family` trailer (23 %, read 2026-12-25).
- A fix repairs one case; the walk kept taking features while the same hotspot produced the next fixes.
- 0308 closes a class when one fix repeats; nothing yet stops new work while the share of defects stays high.

## Decision

- **The walk reads the defect share of the batch**: the commits since the sha in `~/.jagt-loop/start`, or the last 7 days when it is absent;
  the share is the commits with a `Defect-family` trailer over all commits.
- **Over 20 %** the walk prints first the top hotspot of `defect-stats.sh --hotspots` and its open proposal in the architecture register.
- **Wave 1 holds no feature or enhancement but the structural task**: a task the register row names in its `task` cell, or whose `Spec` file
  the row names; a task In Progress stays. Every other feature or enhancement is held, with a `holds` line, until the share falls.
  Bugs, chores and the release chain stay launchable: a bug's fix is itself work on the class.
- **With no structural task** the walk prints `structural task missing for <hotspot>` and launches no feature or enhancement.
- **A register row ties to a hotspot by its `concept` cell**: package paths, a concept covering its package and every package below.
- **A share over 20 % with no thin place** (no concept with 3 fixes) holds nothing: there is no hotspot to name.
- **What it replaces**: the walk's board order alone, which took a feature while its hotspot kept breaking.
- One reader: `defect-share.sh` counts, the jar's `DefectPressure` judges; no model call.

## Rejected

- A task-by-task check at start: a guard sees one task, the share is a property of the batch.
- Holding bugs and chores too: a fix is work on the class, and the release chain must stay reachable; the owner's order is "before any feature".
- A moving window of commits: the loop's start sha is the batch the owner reads.

## Reopen when

- The share stays over 20 % for two batches with a structural task done each: the threshold or the tie changes.
- The walk idles on `structural task missing` for more than a day: the loop opens that task itself.
