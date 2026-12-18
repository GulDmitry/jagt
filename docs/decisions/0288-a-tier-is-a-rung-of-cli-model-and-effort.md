# 0288 — A tier is a rung of CLI, model and effort

[← decisions](README.md) · supersedes in part: [0274](0274-a-stop-has-one-lift-verb.md)
· rule: [`task-stops`](../../openspec/specs/task-stops/spec.md)

## Status

Accepted 2026-12-13 by the owner's order: a lift may change the CLI and the effort, not only the model.

## Context

- 0274 made `agent.tiers` a list of model names on one `agent.cli`.
- A task stuck on one CLI may pass on another, and effort moves the result as much as the model does.
- A chore needs no heavy start; a bug may.

## Decision

- A tier is a rung: a map of `cli`, `model` and `effort`; `agent.tiers` is the ordered ladder, `agent.model` is gone.
- The default ladder is sonnet at medium, sonnet at high, opus at high.
- A lift on an UNCHANGED_FAILURE stop starts the session fresh on the next rung, which may name another CLI.
- The work carries over through `task_notes.md`.
- A `routes` table maps a task's tracker type to its starting rung; an unmapped type starts on rung one.
- Startup refuses a rung its driver does not accept, and a `jagt.yml` still setting `agent.model`.
- 0274's one lift verb, its trigger and its rule that a rung is never sticky stand.

## Rejected

- A second key beside `agent.cli` for the lift's CLI: two places for one ladder.
- Routing by task size: no measure of size exists yet.

## Reopen when

- A store shows a lift to another CLI ending a stop no more often than a lift on the same CLI.
