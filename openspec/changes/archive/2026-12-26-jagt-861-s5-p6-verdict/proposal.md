## Why

Six fixes since the register (a driver reading no infrastructure exit, a beat counting red reads, an offer guard, a session leaving early, a restart pressing again, a later green) each met one pipeline's read where several hold a deploy commit. `DeployHoldings` held two reads but no function said how they combine.

## What Changes

- `DeployVerdict.over` is the one pure function of the pipelines holding a deploy commit: green only when every required one is green, red when any is red, unreadable, else pending.
- A red pipeline a later green holds is not required. `DeployHoldings.standing` and `disproved` call it and nothing else derives a verdict.
- Row `deploy-verdict-one-function` fails a second caller. No behaviour changes.
