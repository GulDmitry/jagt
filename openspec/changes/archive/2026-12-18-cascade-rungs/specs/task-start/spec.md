## ADDED Requirements

### Requirement: A task starts on the rung its type routes to
`agent.tiers` is a ladder of rungs, each a map of `cli`, `model` and `effort`, sonnet at medium, sonnet at high, opus at high by default.
A start SHALL run on the rung `routes` names for the task's tracker type, else on the first rung.
#### Scenario: A mapped and an unmapped type
- **WHEN** `routes` maps `chore` to rung two and a `chore` task starts, then a `bug` task starts
- **THEN** the chore starts on rung two, and the bug, which `routes` does not map, on rung one
