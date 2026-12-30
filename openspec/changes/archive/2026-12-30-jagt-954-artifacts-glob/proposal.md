## Why

The Artifacts tab missed a role's report such as `acceptance-report.md`: it resolved each declared name as one literal path, so a wildcard name never matched.

## What Changes

- `Artifact.matches` resolves a declared name against a worktree file name: a wildcard stands for the part in between, the evidence folder for its `report.json`.
- The tab lists every matching top-level file per document in declared order, sorted by name, and opens each one listed.
