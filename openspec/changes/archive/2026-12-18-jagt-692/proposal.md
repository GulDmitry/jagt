## Why

The master spec leaves a refused press to the human; the cases spec stops the task until a human's `lift`, and the code follows it.
jagt runs unattended, so a stop for the Master's own wrong answer halts a cycle nobody watches.

## What Changes

- A Master move no case allows stops nothing: it is written to `misses.jsonl`, and the Master is asked again, told the moves its cases allow at that status.
- A second refusal on unchanged input leaves the question to the human, with no stop and no lift.
- A step no case names, set off by jagt or a human, and a report no case takes keep their stop.
- Out of scope: the Master's brief, extending the cases.

## Capabilities

### New Capabilities

### Modified Capabilities

- `cases`: a Master move no case allows is asked again, never a stop.
- `master`: a press no case allows is asked again, replacing "a refused press leaves the question yours".
