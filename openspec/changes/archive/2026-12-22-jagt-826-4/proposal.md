## Why

The `supervisor` requirement "The board installs and restarts it" passes 500 characters, which `SpecLimitsTest` and
`openspec validate --strict` refuse.

## What Changes

- The two sentences on a moved or missing staged link become one; the scenarios already carry their detail.

## Capabilities

### Modified Capabilities

- `supervisor`: the same facts, fewer words.

## Impact

`openspec/specs/supervisor/spec.md` only.
