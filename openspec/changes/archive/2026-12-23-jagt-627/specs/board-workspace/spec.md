## MODIFIED Requirements
### Requirement: The history names who asked
Each step of a task's status history SHALL name who asked for it (`task/turn/ActionOrigin`), the opening step what opened the task: the
board, the palette, a task session's MCP call, the root session's or the tracker. A step jagt took unasked names nobody. A step's reason
SHALL show in its hover alone. The history holds 50 steps; past that the oldest after the opening step drop. Consecutive repeats of
one run of steps SHALL show as one entry with its count and span; unfolding shows every step.
#### Scenario: Opened twice, then the root moves one
- **WHEN** ABC-42 is opened on the board and ABC-43 by an `initialize_task` call
- **THEN** ABC-42's first step reads `board` and ABC-43's `mcp`
- **WHEN** the root session, holding the Master token in no task's worktree, moves ABC-42
- **THEN** that step reads `root`, and ABC-42's session does not take it as its own answer
#### Scenario: Why a step was taken
- **WHEN** ABC-42's session hands back with `why` "work done, tests green, ready for review"
- **THEN** hovering its REVIEW_PENDING step reads that sentence, and neither the card nor the step's row shows it
#### Scenario: A long task
- **WHEN** ABC-42 opened on the board takes a 60th step
- **THEN** its first step still reads `board`, the next 49 are the most recent, and no status is charged the time between
#### Scenario: A run repeats
- **WHEN** ABC-42 takes verifying, not shipped and pushing three times **THEN** one entry reads ×3 with its span and unfolds to nine steps
