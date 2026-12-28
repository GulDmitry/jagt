## Why

Ten Master-verdict fixes in 30 days: four job classes each re-derived who may act and re-ran on the same verdict every tick.

## What Changes

- `MasterReaction.react` is the one pure function of what the Master does about a verdict: press, return, leave to the human, ask or wait.
- `MasterVerdicts`, `MasterPlanVerdicts`, `MasterAnswerJob` and `MasterReviewJob` execute and log its answer and decide nothing.
- A returned, asked or unread verdict already recorded for its round is waited on, not acted on again; a ship still retries until it ships.
- Row `master-reaction-single-table` fails a rights or settled check outside `react`; the properties pin at-most-once, the human's gates and the unread verdict.
