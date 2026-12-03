## ADDED Requirements

### Requirement: `act` stops itself after three bad endings
Three tasks in a row the Master moved in `act` ending silent, in a deploy conflict or reverted SHALL stop `act`
(`MasterBrake`). A silence counts after its own last move; a deploy resets the count, a restart does not.
#### Scenario: Three tasks it moved end badly in a row
- **WHEN** the third one is stamped silent, conflicts on deploy or is reverted
- **THEN** it only judges, across restarts, until you press the header's `act stopped`
- **AND** a strike counts when the Master ships ABC-42 and its session falls silent, none where you converse in its window and it idles

### Requirement: Every Master step is seen in the role's log on the board
The Master's steps SHALL be lines of its feed, shown by the board's
[role log](../board/spec.md#requirement-every-enabled-model-roles-log-opens-in-the-boards-pane).
Each start rolls `jagt-master.log` into `.1`.
#### Scenario: You want to know why a window opened or closed
- **WHEN** the Master answers, asks, returns, starts, ships, deploys or stops `act`
- **THEN** the Master's log shows it with the task, and an answer with its question and decision

## MODIFIED Requirements

### Requirement: A task's work stays in the task
Work a task needs SHALL be done in it, on its own branch, and the Master SHALL open no task: work its answer names as a
new task opens nothing, the session told only you open a task. A repository the task lacks is asked for and attached,
never opened as a task: [repo-attach](../repo-attach/spec.md#requirement-a-running-task-gains-a-repository).
#### Scenario: The Master's answer holds a `do` line
- **WHEN** in `act` it answers a session naming `do proj drop the old keys from main` as a new task
- **THEN** no task opens; the session does that work on its own branch
