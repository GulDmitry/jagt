## Why

`roles.master.mine` is one list for every task. On a long task the human wants to hand `replan` to the Master for that task alone.

## What Changes

- A task stores the plan rights (`scope`, `plan`, `replan`) the human handed to the Master; every Master plan decision reads them.
- `act <task> <right>` hands one, `act <task> <right> back` takes it back; the Master cannot run it.
- The card's title hover lists the rights the human keeps and those the Master holds on that task; it replaces no control, since `act` is the control.
- Two scenarios merge into one line each in `board-workspace` and two lines of one scenario merge in `master`, to keep each page at 200 lines.
