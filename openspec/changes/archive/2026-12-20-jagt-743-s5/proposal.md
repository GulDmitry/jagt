## Why

A review sweep on a request with many threads ran 28-43 turns and about 6M cached input tokens, re-reading the request each turn.

## What Changes

- The review sweep prompt asks for one read of the request and one read of its pipelines, never a re-read.
- `orchestrator.assistant.maxTurnsByKind` caps the model turns of a kind of read, 8 for REVIEW_SWEEP; a run past it fails as a failed read.

## Capabilities

### Modified Capabilities

- `usage-limits`: a headless run is also held to a per-kind turn cap.
