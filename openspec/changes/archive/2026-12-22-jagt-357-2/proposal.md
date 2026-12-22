## Why

`SpecSymbolsTest` fails: the `spec-changes` page names `SpecEditCommits`, a test helper, where its other rule names carry the `Fitness` or `Test` suffix.

## What Changes

- The "A spec changes only by its change" requirement names `SpecEditByChangeFitness`, the rule that enforces it.

## Capabilities

### Modified Capabilities

- `spec-changes`: the same requirement, naming its rule.

## Impact

`openspec/specs/spec-changes/spec.md` only.
