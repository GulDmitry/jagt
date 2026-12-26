# 0377 — A Master run answers the worst write it met

[← decisions](README.md) · spec: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) · on
[0375](0375-a-write-answers-a-writing-and-a-gone-one-is-a-gone-run.md),
[0369](0369-a-job-run-returns-its-outcome.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, fifth slice of register row P16; it ends 0375's clause that callers of `MasterDecisions.record` do not map it.

## Context

- 0375 left `MasterDecisions.record`, `returned`, `answered`, `notDue` and `shipped` answering a `Writing` that `MasterVerdicts`,
  `MasterAnswers` and `DecisionRounds` dropped: a `Gone` or `Unwritten` decision reached no job outcome.
- `PanelReview` sat at the PMD coupling ceiling, its round building beside the review and its write.

## Decision

- **`Writing.and(next)` is the worse of two writes in one run**: `Unwritten` over `Gone` over `Written`; the first of equals stands.
- **`job/verdict/Acted(didMove, written)` is what a Master act answers**: whether it moved the task, and its worst write.
  `Acted.outcome()` is `JobOutcome.of(written)`; `MasterAsker`, `MasterAnswerJob` and `MasterReviewJob` return it;
  `JobOutcome.settled` picks among several.
- **Every write of a Master act is combined**: `MasterDecisions.returned`, `answered`, `shipped`, `ReviewedRounds.reviewed` and `DecisionRounds.write`
  answer a `Writing`; `notDue` answers `Optional<Writing>`, empty when its cause stood.
- **`PanelRounds.of` builds the round per role**, moved out of `PanelReview`; `PanelReview` returns `reviewed.and(stored)`.
- **`ChannelPostsTest` flake**: SLF4J's substitute logger (`LoggingReadyFirst`) and logback's `addAppender` are ruled out;
  it stays in the flaky register unreproduced, no fix claimed.

## Rejected

- A `boolean` plus a side channel for the write: two answers for one act, and the write lost on the first caller to drop it.
- `PanelRounds` as an instance: it holds no state and no collaborator.

## Reopens when

- A Master act writes a record that no `Acted` carries, or `ChannelPostsTest` is red again with its files unchanged.
