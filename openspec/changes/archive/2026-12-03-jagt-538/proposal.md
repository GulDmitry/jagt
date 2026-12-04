## Why

An editor wrote its own key under `branch.<name>` in a task repository's config and the task parked; no human refuses such a key.

## What Changes

- No `branch.<name>.*` key is recorded in `GitTrust`: each names a ref or a remote, whose url stays recorded.

## Impact

- `openspec/specs/git-trust/spec.md`
