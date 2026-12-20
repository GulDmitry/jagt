## Why

A live task spent 34 h of human wait on 28 question waits. Several were answered by the task's plan, its notes, a recorded decision or the code.

## What Changes

- Before it asks the human, the Master searches the plan, the task's notes and decisions, and the code.
- Where one settles the question, the Master answers and cites the file; only a question none settles goes to the human.
- The code already routes by right, not by topic (`humans()`): no code change.

## Capabilities

### Modified Capabilities

- `master`: scenario "A session stops to ask" gains the search rule; page budget kept by merging scenarios.
