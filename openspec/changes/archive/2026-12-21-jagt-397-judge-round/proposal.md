## Why

A headless role's claim left unanswered stalled the task, and `CaseDoor` and `CheckerOutcomes` wrote stops beside the
reconcile job; decision 0260 puts every such retry and stop in the reconcile job's judge round row.

## What Changes

- Each claim `MasterClaims` and `CheckerOutcomes` write stamps the judge round's beat.
- Past its ceiling an unanswered claim is undone and claimed once more; past the next, the Master leaves it to the human.
- A `MISS` from `CaseDoor` and the `ACCEPTANCE_*` stops are recorded as facts the reconcile job stops the task on.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: the judge round row's claim and the stops it writes from recorded facts.
- `task-stops`: the reconcile job sets `MISS`, `ACCEPTANCE_FAILED` and `ACCEPTANCE_UNREAD` too.
