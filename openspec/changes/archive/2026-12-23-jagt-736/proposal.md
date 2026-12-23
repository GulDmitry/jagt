## Why

The code reviewer reads a request's description and diff together, so the description's account is in front of it while it reads. Whether a first read of the diff alone finds more mismatches is not measured.

## What Changes

- `coldRead` in `review.yml`, off by default: a first call sees the diff alone and describes the change; the review holds that account against the description or the approved plan.
- `roleEval -Prole=code-reviewer -PcoldRead=true` measures it; the key stays off whatever the counts say.
