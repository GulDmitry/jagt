## Why

A document no link reaches is never read, and a practice with no named source drifts from its vendor's own documents.

## What Changes

- `DocLinksTest` fails on a tracked document that `AGENTS.md` does not reach by relative links.
- `docs/technology-sources.md` holds each third-party technology's official source, version and check date; `TechnologySourcesTest` fails on a missing technology or field.

## Capabilities

### Modified Capabilities

- `spec-changes`: the entry-point requirement adds reachability.

### New Capabilities

None; `spec-changes` gains a requirement for checked technology sources.
