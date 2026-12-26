## Why

Five helpers under `job/` still booked a handled failure through `JobFaults.faulted`, and an async item booked its own, a second channel beside the outcome the job returns (decisions 0370, 0372).

## What Changes

- `WorkspaceRequests`, `DeployFixWorktrees`, `ReviewReads`, `RequestClosedRead` and `RequestProposer` return their failure; the owning job returns `Faulted`.
- `BaseRedRuns` and `AutoReviewPolls` run their items on another thread through `JobFaults.carry`, which isolates a `PortFailure` and books it against the run that carried it.
- `PreShipReview`, `CodeReviewJob` and `BotAnswerJob` return the first fault of the reads they made.
- `ProjectClonesJob` at start catches nothing through the job port: a configuration it cannot read is logged WARN and the next run asks again.
- `JobFaults.faulted` and the row `job-catches-report` (`JobCatchFitness`) are gone.
