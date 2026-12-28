## Why

The Master's decision, round and ship writes answered a `Writing` that `MasterVerdicts`, `MasterAnswers` and `DecisionRounds` dropped: a `Gone` or `Unwritten` write reached no job outcome (decisions 0375, 0377).

## What Changes

- `Writing.and` combines two writes: `Unwritten` over `Gone` over `Written`.
- `job/verdict/Acted` answers a Master act: whether it moved the task and its worst write; `MasterAsker`, `MasterAnswerJob` and `MasterReviewJob` return its outcome.
- `MasterDecisions.returned`, `answered`, `shipped`, `ReviewedRounds.reviewed` and `DecisionRounds.write` answer a `Writing`; `notDue` answers `Optional<Writing>`.
- `PanelRounds` builds the panel's rounds, out of `PanelReview`.
