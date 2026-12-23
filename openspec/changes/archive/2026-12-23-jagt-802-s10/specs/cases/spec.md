## MODIFIED Requirements

### Requirement: What no case names is a miss
A miss SHALL be refused: a step no case names at its status (`by:` jagt, human or master; a session's MCP call
sets off jagt's), a reply the open step does not take (`by: session`) or a Master move no case allows. It SHALL be written as
`{at, task, step, status, by}` to `misses.jsonl` beside `state.json` (rolled at 1 MB).
A step miss SHALL stop the task until a human's `lift`, never a Master move.
A reply miss SHALL be refused in the report call and stop the task at the third in one turn.

#### Scenario: A step at a status no case names
- **WHEN** a deploy check is relayed to ABC-42 at IN_PROGRESS and `deploy` is sent at DEPLOYED alone
- **THEN** the session hears nothing, `misses.jsonl` holds the line for ABC-42, and the card asks `lift the stop`
- **AND** its hover reads `no case sends deploy at DEPLOYED, set off by jagt`

#### Scenario: A step set off by someone its case does not name
- **WHEN** you set off `deploy` at DEPLOYED and its only case says `by: jagt`
- **THEN** the session hears nothing and `misses.jsonl` reads `by: human` for it

#### Scenario: A round into a closed task
- **WHEN** a sweep reads open threads on ABC-42 at DONE **THEN** nothing is relayed and the sweep says no case sends the round

#### Scenario: The Master meets a stopped task
- **WHEN** ABC-42 stopped on a miss and its session asks a question in `act` **THEN** the Master leaves the question to you

#### Scenario: A press no case allows
- **WHEN** your copy's `deploy` case says `at: APPROVED`, ABC-42 reaches REVIEWED in `act` and the Master answers its session's question with `deploy`
- **THEN** the task does not stop and `misses.jsonl` names `deploy` at REVIEWED by `master`
- **AND** the Master is asked again, told the moves its cases allow at REVIEWED
- **AND** `roles.master.mine` and `humanPaths` still keep a move the human's where a case allows it

#### Scenario: A miss the Master set off
- **WHEN** the Master's second answer to ABC-42's question is refused on unchanged input
- **THEN** the question stands for you, the task has no stop, and nothing waits for a `lift`
- **AND** only a human extends the cases

#### Scenario: A report is applied where a case takes it
- **WHEN** a report arrives while a turn is open
- **THEN** it is applied only where a case naming the turn's step takes its status and kind; joined steps take what any of their cases takes
- **AND** a report with no turn open, or to a step no case names, is applied as before
- **AND** ABC-42's open deploy check taking IN_PROGRESS from its session sends ABC-42 back to work

#### Scenario: A reply no case takes
- **WHEN** ABC-42's deploy check is open and its session reports CI_POLLING
- **THEN** the call is refused in the turn naming the replies the step takes, nothing is applied, and ABC-42 is not stopped
- **AND** `misses.jsonl` names `deploy` with `by: session`, `got` and `expected`
- **WHEN** the session then reports a reply the step takes **THEN** it is applied and no `lift` is owed
- **WHEN** ABC-42's session sends a third reply of one turn that the step does not take **THEN** the card asks `lift the stop`

#### Scenario: A ship with nothing new to push
- **WHEN** the Master ships ABC-42 whose tree is clean and branch pushed, and its session replies CI_POLLING with `no_changes`
- **THEN** the reply is taken and ABC-42 is not stopped

#### Scenario: A progress note during a step
- **WHEN** ABC-42's ship, sent at REVIEW_PENDING, is open and its session reports SHIPPING with outcome plain
- **THEN** the report is recorded, ABC-42 keeps its status and its turn, and no miss is written
- **AND** a plain report restating the status the step was sent at is a miss
