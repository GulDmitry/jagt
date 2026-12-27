## Why

A `command` code host prints the state of one commit and lists no branch. `CommandPipelines.onBranchSince` answered `Answer.failed`, so every read of a red deploy logged a WARN and marked a lost reach on the board's head, though the driver had lost nothing.

## What Changes

- `CommandPipelines.onBranchSince` answers `Answer.unavailable()`: a `Gone` read, no WARN, no lost reach.
- `WindowScreen.taskWindowState` and `lastWindowActivityMillis` answer a `Reading`, as the other window reads do (decision 0380); `PortReadsFitness` counts int, long, double and enum answers.
- Scenario `A command reads one commit` of `deploy-check` states the driver's answer.
