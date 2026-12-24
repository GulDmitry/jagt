## Why

Stops alone are one of the sources the design names. Red check rounds, rated-down review notes and acceptance failures are
already recorded by jagt; the role reads them from those records, with no new record or format.

## What Changes

- The role reads three more sources, each after its own cursor: `moves.jsonl` (red checks on a head), the code reviewer's
  statistics (notes a human rated down) and each checker role's results (not met, failed).
- A source is a `RefineSource`; a run reads all of them and a source that cannot be read keeps its cursor.

## Capabilities

### Modified Capabilities
- `refine`: its sources.

## Impact

`job/refine`, `CheckerRecords.entries`. The Master's disagreement and the transcripts stay later sources.
