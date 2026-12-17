## Why

The silent-session ladder lived in its own job beside a resubmit job, each deciding a retry, a restart and a stop;
decision 0260 puts every such decision in the reconcile job's step rows.

## What Changes

- A session turn's beat is stamped when a turn opens, a report lands, a read finds the session working or a human lifts.
- Past `watchdog.staleAfter` with no beat, the session turn row nudges a running session once, then relays the standing
  instruction to a fresh session once, naming an untaken round, then stops the task as `SILENT` naming that round.
- `SilentWake` and `NudgeResubmitJob` go; a relay that cannot be told puts its turn back and stops nothing.

## Capabilities

### New Capabilities

### Modified Capabilities

- `cold-prompts`: the silent ladder is the session turn row, counted from the last beat.
- `task-stops`: an untaken round past its ceiling restarts the session once, then stops naming the round.
- `cases`: a failed telling puts the turn back and leaves the stop to the session turn row.
