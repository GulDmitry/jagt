## Why

A new or changed rule, spec or skill text could land with no proof that a light model finds it or that a mid model follows it.

## What Changes

- A commit adding or changing a rule text carries a docs-eval case naming it; a harness guard refuses it otherwise.
- A case is a `docs-navigation` case (Haiku finds the file) or a `docs-decision` case (Sonnet at medium effort follows the rule).

## Capabilities

### New Capabilities

### Modified Capabilities

- `engineering`: a changed rule text has its docs-eval case.
