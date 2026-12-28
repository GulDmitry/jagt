## Why

Whether the Master's hand-back review beats the session's own self-review is unmeasured. The pilot needs a setting that leaves a handed-back round to the human, with the Master still reading plans.

## What Changes

- `roles.master.mine` accepts the step `review`: the Master reads no hand-back round, the card is the human's, the session is not told to wait.
- A plan is read as ever; the session's own `<self_review>` before hand-back is unchanged.

## Capabilities

### Modified Capabilities

- `master`: the human keeps what `mine` names, `review` included.
