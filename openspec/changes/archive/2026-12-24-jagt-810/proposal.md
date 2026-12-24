## Why

A stop reaches the human who can end it only through the one `stopped` point. A design stop belongs to the design's approver, a budget stop to whoever owns the spend.

## What Changes

- Seven stop reasons type the `TaskStop` triggers: `design`, `not-reproducible`, `budget`, `protected-path`, `missing-check`, `loop`, `infra`.
- Each reason has a built-in point `stopped-<reason>`; a stop whose reason point is routed tells it instead of `stopped`; an unrouted reason tells `stopped` as before.
- `notifications.stops.<reason>.role` names who can end that stop, filled into `{who}`.
- `stops.jsonl` lines carry the reason.
