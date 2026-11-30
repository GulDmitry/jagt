## Why

A stopped card offered `lift` and `escalate` for one question; two controls for it break the interface rule.

## What Changes

- `lift` is the only lift verb; on an UNCHANGED_FAILURE stop with a model above the session's, it starts the session on that model.
- The Master's `escalate:` answer and `escalate` move are gone.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-stops`: one lift verb; a repeated failure lifts on the next tier.
- `master`: the verbs the Master presses no longer include `escalate`.
