## Why

A finished task keeps its statuses only, so no real task can be replayed through `TaskReducer` and a regression it met cannot become a test.

## What Changes

- `TaskReducer` reports each move it applies as `AppliedMove`; six writes beside the chart became chart moves.
- `MoveJournal` appends each applied move to `records/moves.jsonl`, stamped from the clock where the door had no time.
- Decision 0303 names the journal.
- Scenarios that said one thing in two headings fold into one, to stay inside the page's line budget; no case is lost.

## Capabilities

### Modified Capabilities

- `task-flow`: the table requirement gains the applied-move report and its journal scenario.
