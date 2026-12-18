## Why

A repeated failure lifts on the next model of one CLI; a stuck task may need another CLI, and a chore needs no heavy start.

## What Changes

- **BREAKING** `agent.tiers` is a list of rungs, each a map of `cli`, `model` and `effort`; `agent.model` goes.
- The first rung is where a session starts; a lift on an UNCHANGED_FAILURE stop starts it fresh on the next rung, which may name another CLI.
- A `routes` table maps a task's tracker type to its starting rung; an unmapped type starts on rung one.
- Startup refuses a rung whose CLI, model or effort its driver does not accept, and a `jagt.yml` still setting `agent.model`.
- The default ladder is sonnet at medium, sonnet at high, opus at high.
- Out of scope: routing by task size, the `next-model:` line of `task_notes.md`, an antigravity driver.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-stops`: a lift on a repeated failure starts the session on the next rung.
- `runtime`: a fresh start runs the rung's CLI, model and effort.
- `startup`: a rung the driver does not accept, and `agent.model`, are refused.
- `task-start`: a task starts on the rung its tracker type routes to.
