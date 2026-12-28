## Why

A change adding main files passed every `testsFor` line yet broke `SpecGovernsTest` and `PortsMapTest`: `testsFor` never named the root rule tests that count main files or read the ports table.

## What Changes

- `testsFor` names `SpecGovernsTest` for a main, board, role or script file or a spec.
- `testsFor` names `PortsMapTest` for a port file or `ARCHITECTURE.md`.

## Capabilities

### Modified Capabilities

- `engineering`: the "Practices name their checks" requirement gains one bullet.

## Impact

`Classifier` in `build-logic` and its `TestsForTest`.
