## Why

A session that tests jagt runs its own copy while the human's live one runs. Nothing says what two instances may
share; decision 0295 does.

## What Changes

- `orchestrator.instance` names the instance; a copy derives its folders and tmux server from it and is refused where it would share.
- A per-repository lock keeps one live instance on a repository.
- `instance start` and `instance stop` run and remove a copy.

## Capabilities

### New Capabilities

- `instances`: copies are isolated; the lock; the two commands; where a copy is refused.
