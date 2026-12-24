## Why

The human's own recurring work, a tracker sweep first, has no home: jagt runs only the jobs it ships.

## What Changes

- `jagt.yml` lists custom jobs under `jobs.custom`, each of four keys: `id`, `cron`, `prompt`, `tools`.
- This step reads and validates the entries; the run, the answer shape and the row follow in later changes.
