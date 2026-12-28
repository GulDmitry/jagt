# 0381 — A standing verdict stamped again answers its write

[← decisions](README.md) · spec: [`master`](../../openspec/specs/master/spec.md#requirement-a-base-only-move-keeps-the-verdict) · on
[0377](0377-a-master-run-answers-the-worst-write-it-met.md),
[0375](0375-a-write-answers-a-writing-and-a-gone-one-is-a-gone-run.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, sixth slice of register row P16, after 0377.

## Context

- `MasterReview.restamp` turned the `Writing` of `ReviewSeal.store` into a boolean: a failed stamp read as "not carried".
- The panel then read the round again over a verdict that stood, and the job outcome never named the failure.
- `MasterReview.settle` and `ReviewSeal.reconcile` told the master region what the verdict file says, and answered nothing.

## Decision

- **`restamp` answers `Optional<Writing>`**, empty where no verdict was stored; `RoundFingerprints.carried` and `PanelReview.review` pass it on, so a
  verdict that stands is never read again for a write that failed: the job returns `Faulted` or `Gone`, and the next tick stamps it again.
- **`settle`, `reconcile` and `clearSeal` answer a `Writing`**: `Gone("task <id>")` where `StateService.reduce` finds the task left the state.
  `MasterReviewJob` combines it with the act's outcome through `JobOutcome.settled`.
- A file that could not be read still says nothing: the seal stands, `Written`.
- **A kept-record write goes through `KeptRecords` and answers a `Writing`; the caller acts on `Unwritten`** (a held start is faulted, a discard says
  `not discarded`). Row `record-writes-typed` counts every other `AtomicFiles` write; its floor only falls.

- **Every other kept record goes through `KeptRecords` too**; a caller that threw before throws through `Writing.orThrow`, one that logged still logs
  the cause, and `AlertLedger.keep` answers its `Writing` so the usage job faults while it still sends its banners.
- `UnknownAuthors` and `DraftFiles` go through it too: the row is 0, its excepted files are the only direct writers.

## Rejected

- Keeping the boolean and reading the round again on a failed stamp: a model read bought for a disk fault.

## Reopens when

- A Master job writes a record that its outcome does not carry.
