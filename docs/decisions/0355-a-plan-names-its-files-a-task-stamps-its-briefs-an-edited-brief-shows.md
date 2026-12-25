# 0355 — A plan names its files, a task stamps its briefs, an edited brief shows

[← decisions](README.md) · rules: [`protocol`](../../openspec/specs/protocol/spec.md),
[`review`](../../openspec/specs/review/spec.md), [`refine`](../../openspec/specs/refine/spec.md),
[`judgement-resilience`](../../openspec/specs/judgement-resilience/spec.md)
· on [0006](0006-the-machine-owns-every-move-a-model-only-judges.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-25, decided by the owner; source: the review of a book on agent meshes.

## Context

- A plan states what a session means to change; no read compared the diff with it.
- The finished log cannot say which Master brief or model judged a task, so a verdict change cannot be tied to a brief change.
- A human's edit of a brief leaves the shipped evals proving a text nobody runs.

## Decision

- **A plan lists its files under `## Files`**; jagt parses it, and a review round quotes each changed file the plan, a `side-change:` line
  or an `agent-file:` line leaves unsaid. The quote is advice: it never refuses `ready` (0006: the machine owns every move, a model judges).
- **`done` stamps the finished row** with the digest of each role's brief in force and the Master's model, spending no tokens.
  `stats` counts the Master's verdicts per version; a collected disagreement names the master brief digest.
- **An edited brief is one plain mark in the head**, from a read of `roles/<id>/brief.md` against its `.dist`:
  it names each file and ends on the read that finds them equal.
- **Where each gate sits** (0285): the plan quote at the review round, the stamp at `done`, the mark at the board's state read.
- **What the mark replaces**: nothing. A card stops on no edit, and no job refuses on one.

## Rejected

- Refusing `ready` for an unlisted file: a plan is a statement of intent, and the Master already judges unasked scope from the diff.
- Stamping at the task's start: every part of the task record already holds eight components, and `done` reads the same briefs.
- Running the evals on an edited brief: a model call per edit, for a text the human chose.

## Reopen when

- Advice on unlisted files is rated down in most rounds: the quote is noise and goes.
- No refine item or `stats` line ever names a digest in a quarter: the stamp is unread and goes.
