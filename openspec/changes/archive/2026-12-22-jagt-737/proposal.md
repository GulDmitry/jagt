## Why

Nothing proves a light model finds the doc a task needs: the read-first table of `AGENTS.md` could rot with no check failing.

## What Changes

- `docs/eval/*.yml` holds one case per read-first row: a typical task and the files it needs.
- `docsEval` starts each task in a clone of the working tree through the lightest model and passes a case when the model opens those files in 2 of 3 runs.
- `DocsCasesTest` holds the cases to the table with no model.

## Capabilities

### Modified Capabilities

- `engineering`: a read-first row has its navigation case.
