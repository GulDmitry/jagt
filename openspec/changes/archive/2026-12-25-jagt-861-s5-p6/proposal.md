## Why

A deploy's verdict came from two reads in two classes: the pipeline on the commit, and a later green pipeline held only for a red one.
A pipeline red on infrastructure was judged and retried before any later green was looked at, so a superseded red cost retries and a stop.

## What Changes

- `DeployHoldings` reads every pipeline holding a deploy commit (its own, the newest later one on the deploy branch) and derives the one
  pipeline that stands for it; `DeployPipelines` and the conflict read take that verdict.
- A later green stands for a red own pipeline of either cause before its cause is judged: no infrastructure retry and no `INFRA` stop for a red a later green holds.
- Row `deploy-pipelines-one-reader` counts a read of a commit's pipelines outside `DeployHoldings` (max 0).
