## Why

`MasterReview.restamp` turned its write into a boolean: a failed stamp read as "not carried", so the panel read the round again and the job outcome never named the failure. `settle` and `reconcile` told the master region without answering whether it landed.

## What Changes

- `MasterReview.restamp` answers the `Writing` of the stamp, empty where no verdict was stored; `RoundFingerprints.carried` and `PanelReview.review` pass it on.
- A verdict that could not be stamped again is not read again by the panel: the job's outcome is `Faulted` with the cause, or `Gone`.
- `MasterReview.settle` and `ReviewSeal.reconcile` answer a `Writing`, `Gone` where the task left the state; `MasterReviewJob` combines it with the act's outcome.
