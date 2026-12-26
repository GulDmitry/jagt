## Why

A helper under `job/` still booked a handled failure through `JobFaults.faulted`, a second channel beside the outcome the job returns (decision 0370).

## What Changes

- `TaskJob.run` returns a `JobOutcome`; a task job's run answers the first `Faulted` of its tasks, else the first `Gone`, else `Ran`.
- `ProjectCloner`, `StopReadJob`, `RestartAskJob`, `HeldStartResume`, `IntakeStart`, `CustomJobRuns` and `CheckerReads` return their failure; the owning job returns `Faulted`.
- A catch that returns `JobOutcome.faulted` is not silent for `silent-catches`.
