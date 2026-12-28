## Why

A `task_visual.md` whose Mermaid fence did not parse reached `PLAN_PENDING`: the Artifacts tab showed a parse error in place of the picture, and the brief's prose rule did not stop it.

## What Changes

- A plan hand-back answering `visualize` yes is refused as `validation` while a Mermaid fence of `task_visual.md` fails Mermaid's own parser.
- `orchestrator.agent.visualize.diagramCheck`: `mermaid` (default) or `none`.
- A parser that cannot run is the board's mark, never a refused report (decision 0297).

## Capabilities

### Modified Capabilities

- `session-brief`: a plan hand-back's picture must parse.
