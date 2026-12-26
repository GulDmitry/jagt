## Why

A Master write to a worktree `done` removed logged INFO inside a service and answered `false`; the Master job could not return `Gone`, and a plan whose worktree vanished was marked unwritten and left to the human (decisions 0369, 0375).

## What Changes

- `task/observe/Writing` is the neutral result of a write to a record jagt keeps: `Written`, `Unwritten(cause)` or `Gone(what)`.
- `JagtJson.write` and `gone`, `MasterReview.write`, `ReviewSeal.store` and `MasterDecisions.record` answer a `Writing`; the service logs no INFO for a dropped write.
- `PanelReview.review`, `PanelPlan.plan` and `MasterPanel.review` and `plan` answer it; a `Gone` plan is not marked unwritten.
- `MasterReviewJob` returns `JobOutcome.of(writing)`: `Ran`, `Faulted` with the cause, or `Gone` naming the worktree.
- `JobOutcome.gone` returns, with its first caller.
