# 0324 — A task larger than one session is composed of parts

[← decisions](README.md) · rule: [`acceptance-probes`](../../openspec/specs/acceptance-probes/spec.md) · on [0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-23. Accepted with the commit landing S4 of its task, after S5 measures it.

## Context

- One session and one worktree set per task: a long multi-repository task started fresh 49 times in 3.5 days, read about 340M
  context tokens, peaked at 266k and re-read a 52 KB `plan.md` each Master round (measured by the investigation task).
- The cuts were clean by repository: an admin module, a gateway, a front end and the docs.
- A per-task fresh-start cap stops such a task; it never makes the next session smaller.

## Decision

- **A task is composed of parts**: the approved `plan.md` holds a `## Parts` block of items: id, repository, slice and the ids it waits for.
- **jagt opens each part's session from that block on approval**, never from a model's answer; a part waits until its dependencies ended.
- **A part's brief holds its slice and the contract it needs**, never the other slices; its fresh starts are counted per part.
- **A part past the cap asks the human**, naming its id and count; the other parts go on.
- **The task ends when every part ends; the board keeps one card** holding its parts ("part", [glossary](../rules/glossary.md)).

## Rejected

- A task per part: the board gets a row per slice and the ticket's one request splits.
- A per-phase limit, compaction or context editing: the API offers them, the CLI cannot be driven through them.

## Reopen when

- Tokens per part, measured on one real multi-repository task, are not below the one-session figures.
