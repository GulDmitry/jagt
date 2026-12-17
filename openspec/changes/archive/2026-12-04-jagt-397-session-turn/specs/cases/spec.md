## MODIFIED Requirements

### Requirement: The turn is a fact on the task
`flow/Turns.next` SHALL alone answer who holds a task's turn from its status, report, stop and the Master's mode and
`mine`; the board's owner maps it. A relay SHALL open the session's turn (`task/turn/Turn`) and its next report close it.
Each starts a turn of its own id, which a Master's verdict answers. A step relayed again with the same facts while
that turn is open SHALL send nothing. What the Master pressed, left or failed to answer SHALL stay on the turn, so a
restart repeats none.

#### Scenario: jagt restarts after a deploy
- **WHEN** ABC-42 was deployed, its check asked and another relay followed, and jagt restarts
- **THEN** the Master presses no deploy again and the session is not told again that ABC-42 is deployed

#### Scenario: The same step twice
- **WHEN** the deploy check of ABC-42 is relayed twice before its session reports **THEN** the session is told once

#### Scenario: The session goes back to work while the Master reads
- **WHEN** the Master is reading ABC-42's question and its session reports in the meantime
- **THEN** the Master's answer is dropped and nothing sets ABC-42 `IN_PROGRESS`

#### Scenario: A human presses a verb while the Master reads
- **WHEN** the Master is reading ABC-42's hand-back and you press `ship`
- **THEN** its verdict, ready, not ready or a question, is dropped and logged with both turns, whatever it says
- **AND** ABC-42 stays `SHIPPING` and its session is relayed nothing
- **AND** a verdict that stands claims its status and turn in one write, and the session is told after it, outside any lock
- **AND** where the session then cannot be told, the task is put back as it was read, the cause logged

#### Scenario: jagt dies while the session is being told
- **WHEN** ABC-42's step is relayed and jagt dies after the session was told
- **THEN** the turn and its digest were recorded before the session was told, so pressing the step again sends nothing
- **AND** where telling the session fails and jagt lives, the turn is put back, the cause logged and the silence left to its row

#### Scenario: A hand-back made again with no relay between
- **WHEN** the Master judged ABC-42's hand-back, and its session reports IN_PROGRESS then REVIEW_PENDING again
- **THEN** that verdict answers nothing, and the Master reads the new hand-back
