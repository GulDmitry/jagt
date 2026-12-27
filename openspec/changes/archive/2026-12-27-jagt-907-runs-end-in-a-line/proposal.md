## Why

`JobExecution` logged a `Faulted`, `Gone` and `Skipped` run and nothing for `Ran`: a job that did its work, or had none, left no line to read the run back from.

## What Changes

- The runner logs DEBUG `job ran` for a `Ran` run, so every outcome of every job ends in one runner line.
- `JobExecutionEndingTest` runs each `JobOutcome` kind through the runner and fails on a kind it has no case for.
- Scenario `A job handles a failure itself` of `unattended-work` states the line.
