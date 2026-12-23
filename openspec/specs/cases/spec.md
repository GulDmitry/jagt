# cases Specification

## Purpose
Holds the cases saying what jagt may send a session and the Master may do; read it before adding a step or a relay.

## Requirements

### Requirement: The cases are files you may copy
A step jagt relays SHALL reach a session only where a case of `roles/session/cases.md`, else
`roles/session/cases.md.dist`, names it at the task's status; a verb the Master presses, or the replies on its ship,
only where a case of the `master` role's `cases.md` does: `roles/master/cases.md`, `roles/master/cases.md.dist`.
A case a copy lacks SHALL be read from its `.dist`.

#### Scenario: Nothing copied
- **WHEN** no copy of `roles/session/cases.md` or of the Master's `cases.md` exists
- **THEN** every step is sent and every move made where the `.dist` says

#### Scenario: An old copy beside jagt.yml
- **WHEN** `master-cases.md` or `session-cases.md` sits beside `jagt.yml` **THEN** it is not read

#### Scenario: A copy narrows a case
- **WHEN** your copy's `wake` case says `at: IN_PROGRESS`
- **THEN** a session stopped on a usage limit at REVIEW_PENDING is not woken

### Requirement: A case is one section
A case SHALL be a `## <id>` section holding one line saying what it is and the keys its `.dist` describes.
#### Scenario: The keys of a case
- **WHEN** a case is written **THEN** a session case holds `step:`, `at:`, `by:` and `replies:`
- **AND** a Master case holds `move:`, `at:` and `by: master`

### Requirement: A step the Master relays follows its session case
A step the Master relays SHALL take its statuses from its session case `by: master` alone.
A step your verb relays SHALL be one a case `by: human` sends at the task's status.
#### Scenario: A step the Master relays
- **WHEN** your `roles/session/cases.md` sends `answered` by master at IN_PROGRESS and ABC-42 is IN_PROGRESS
- **THEN** the Master's answer reaches the session, whatever the Master's `cases.md` holds
#### Scenario: Your trust while a plan waits
- **WHEN** ABC-42 stands at PLAN_PENDING asking about its changed git config and you press `trust`
- **THEN** the session is told as `plan-answered`, and ABC-42 does not stop

### Requirement: Startup checks the cases against the code both ways
jagt SHALL refuse to start on a case naming no brief step, or a Master case naming no verb it presses.
It SHALL refuse a status, `by` or reply kind that is none, and a Master `by` not `master`.
It SHALL refuse a case missing `replies:` or the line saying what it is, and an id written twice.
#### Scenario: A case naming a missing step
- **WHEN** a case says `step: woke` and the brief has no `## woke`
- **THEN** jagt does not start and names `roles/session/cases.md` and that case
#### Scenario: A case naming no replies
- **WHEN** the `wake` case has no `replies:` line, or one naming the kind `maybe`
- **THEN** jagt does not start and names `roles/session/cases.md` and that case
#### Scenario: A revert
- **WHEN** a case names `move: revert` **THEN** jagt does not start: the Master never reverts
#### Scenario: A relayed step in the Master's cases
- **WHEN** a Master case names `move: answered` **THEN** jagt does not start and names `roles/master/cases.md` and that case

### Requirement: A case's checker is shipped or installed
A case whose `by` is a shipped, uninstalled checker SHALL NOT load, nor its step be required; a `by` neither shipped nor installed SHALL be refused.
A session case's `by` MAY name any installed checker, which SHALL have an `acceptance-round` case `by: <id>`, or start is refused.
#### Scenario: A checker not installed
- **WHEN** no `roles/acceptance` is installed and a case says `by: acceptance` **THEN** it is not loaded, its step not required
#### Scenario: A checker nobody ships
- **WHEN** a case says `by: acceptnce` **THEN** jagt does not start and names `roles/session/cases.md` and that case
#### Scenario: An installed second checker's round is sent
- **WHEN** audit is installed, a case `by: audit` sends the round and audit finds a row not met **THEN** it is sent, no miss
#### Scenario: An installed checker with no case
- **WHEN** audit is installed and no case sends `acceptance-round` by it **THEN** jagt does not start, naming `roles/session/cases.md`

### Requirement: Startup refuses a step no case names
It SHALL refuse a brief step or Master verb no case names, and a relayed Master step no `by: master` case names.
It SHALL refuse a step jagt can send that the brief holds no section for or no case sends.
It SHALL refuse a file it cannot read. Each refusal names the file and the case or move.
#### Scenario: A step jagt sends with no case
- **WHEN** jagt can send `deploy` and no case names it **THEN** jagt does not start and names `roles/session/cases.md` and the step
#### Scenario: A step jagt sends with no brief section
- **WHEN** jagt can send `deploy` and neither brief file holds `## deploy`
- **THEN** jagt does not start and names `roles/session/brief.md` and the step
#### Scenario: A brief step no case sends
- **WHEN** the brief has `## deploy` and no case names it **THEN** jagt does not start and names the step
#### Scenario: A file that cannot be read
- **WHEN** your copy of `roles/session/cases.md` exists and cannot be read
- **THEN** jagt does not start and names the file and the cause, and the `.dist` does not stand in for it
#### Scenario: A move no case names
- **WHEN** no Master case names `add-repo` **THEN** jagt does not start and names `roles/master/cases.md` and `add-repo`
#### Scenario: A relayed step no session case sets off by the Master
- **WHEN** no session case names `answered-under` with `by: master`
- **THEN** jagt does not start and names `roles/session/cases.md` and `answered-under`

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

### Requirement: A relay acts only where the task still stands
Every relay SHALL carry the standing of the task it decided on: `flow/session/SessionStanding`, its status, the way its stop ends and its turn.
It SHALL refuse where the task stands elsewhere by the time it is sent, opening no turn and writing nothing.
Writes that move none of these (usage, polls, silence, probes) never refuse one.

#### Scenario: The turn moved on since the read
- **WHEN** ABC-42's turn was opened or closed after a ship, a verification, a deploy check, a wake or a round was decided on it
- **THEN** that relay is dropped and logged with both turns, whatever step it carries
- **AND** the session is told nothing and no turn is opened

#### Scenario: Only usage was written since the read
- **WHEN** ABC-42's token usage was written after its Master verdict was read **THEN** the verdict is relayed as read

### Requirement: A role.yml copy layers over its .dist
A `roles/<id>/role.yml` SHALL be read over its `role.yml.dist` key by key, nested mappings too, a list or value it
writes replacing the shipped one whole; refused, the `.dist` alone SHALL stand, startup noting why (`InstalledRoles`).

#### Scenario: A copy writes some keys
- **WHEN** `roles/acceptance/role.yml` holds `model: opus`, `trigger: [deployed]` and `tools: {git: false}`
- **THEN** acceptance runs on opus without git, triggered by `deployed` alone, every other key and tool list the `.dist`'s

#### Scenario: A copy that breaks the role
- **WHEN** `roles/acceptance/role.yml` holds `outcomes: []`
- **THEN** acceptance runs as the `.dist` says, and startup notes `role.yml` refused with the shipped file standing
