## Why

A `--tests` filter on `:usecase:test` ran every jqwik property too: `propertyTest` finalized `test` unfiltered, so a
targeted run overran its cap.

## What Changes

- `-Pquick`, set by the turbo pace of `gradle-slot.sh`, drops `propertyTest`, the JaCoCo agent and report, and `pitestDiff`; the release gate keeps them.
- A `test` run filtered with `--tests` is no longer finalized by `propertyTest`; an unfiltered `test`, `check` and `propertyTest` run as before.

## Capabilities

### Modified Capabilities

- `engineering`: a filtered run and a quick run do only their own work.
