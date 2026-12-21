## Why

Every round quoted the task's whole diff, so a later round paid again for code an earlier round had read.

## What Changes

- A round after an earlier reviewed round quotes the diff since that round's commit, with the whole diff's per-repo stat.
- Each reviewed round records its commit per repository in `master-rounds.json`.

## Capabilities

### Modified Capabilities

- `master`: a later round quotes the diff since the last reviewed round's commit.
