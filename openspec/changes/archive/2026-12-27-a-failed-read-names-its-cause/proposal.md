## Why

A sweep reply whose `failure` said `none` was read as a failure with that cause: `pre-ship review failed` and `job faulted` logged `cause=none`, and one task's failed read faulted the whole code-review job.

## What Changes

- `RoundRead.failureOf` reads a `failure` that says none as no failure; the schema field says so.
- `Causes.named` gives `JobOutcome.Faulted` and `LedgerEntry.Failed` a cause that is never blank or none.
- `PreShipReview` logs and ledgers a task's failed read and runs; the job stays clean.
- Fitness row `log-cause-none` bars a literal or defaulted none as a log cause.

## Impact

Requirements `A paid read is judged and asked again` of `protocol` and `The code reviewer reads a task's diff before its ship` of `code-review`.
