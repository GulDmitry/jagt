# 0326 — jagt labels the requests it holds, as the project names

[← decisions](README.md) · spec: [`git`](../../openspec/specs/git/spec.md)
· on [0285](0285-a-guarantee-has-one-gate.md), [0130](0130-every-third-party-is-a-configured-seam.md)

## Status

Accepted 2026-12-24. The owner accepted the opt-in write on 2026-12-22.

## Context

- A consumer's delivery pipeline reads a request's origin, size, first-pass review and stop reason from its labels.
- jagt ships no team's label names; a label is a code-host write nobody asked for in the moment.

## Decision

- **A project's `requestLabels` maps three events to label names**: `opened`, `merged` (no round asked a change) and `stopped.<trigger>`.
  Empty by default: an event naming none costs no call, and jagt ships none of a team's names.
- **Each event has one gate.** `ChosenCodeHost.openRequest` adds the `opened` labels to the draft, so every request jagt creates carries them.
  `StopAnnouncements` adds the stop's, `MergedRequests` the merge's, through `RequestLabelling` and `CodeHost.labelRequest`.
- **Only `github` and `gitlab` write them**: `gh pr edit --add-label`, `glab mr update --label`; `command`, `none` and `replay` answer unavailable.
- **A label only adds, never removes**; a pause sets none; a refusal is a WARN and stops nothing.
- A key naming no event is a startup problem naming the key (`CodeHostCheck`), so a misspelling never goes silent.

## Rejected

- A label per call site: a request jagt opens later would miss its labels.
- A `labelCommand` for `command` projects: no project asked; the seam gains it with its first user.

## Reopen when

- A host refuses labels a project named often enough that the WARN is noise.
