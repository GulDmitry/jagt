## MODIFIED Requirements
### Requirement: The human keeps what mine and humanPaths name
`roles.master.mine` SHALL name the steps (`task/master/MasterRight`) and verbs the human keeps, any `TaskAction` or `GlobalCommand` id. `humanPaths`
keeps a task's ship and deploy where it changes a path they name (`HumanPaths`). The Master SHALL press every other verb through `press_task` and
`run_command` as a human's press, held to a Master case. A command's `whyNotTheMaster` bars it, whatever `mine` says.
#### Scenario: A ship, a reply or a path kept for you
- **WHEN** a round is `ready` and `mine: [ship]`, or the Master ships and `mine: [reply]`
- **THEN** it ships nothing, or the session leaves `review_replies.md` for you
- **WHEN** `humanPaths: ["**/auth/**"]` names a changed path, or the paths are unread **THEN** it presses neither; the Master's log names the path
#### Scenario: A round kept for you
- **WHEN** `mine: [review]` and a session hands back **THEN** the Master reads no round and the card is yours
- **AND** the session is not told to wait; a plan is read as ever
#### Scenario: A verb pressed or kept
- **WHEN** the Master presses `trust`, `lift`, `pause`, `done` or `remove-repo` and a Master case allows it at the status
- **THEN** it runs as a human's press, stamped the Master's; where `mine` names the verb it is refused with `ACTION_NOT_AVAILABLE`
#### Scenario: A command is closed to the Master
- **WHEN** the Master runs `do`, `resume`, `act` or `jobs` **THEN** the first three are refused with their own reason, `jobs` runs as its own
#### Scenario: A session asks for a repository, or it is kept for you
- **WHEN** a session names a configured project it lacks and the Master holds `repo`
- **THEN** it presses `add-repo` once per request, answers in no prose, pings nobody; with `mine: [repo]` it presses nothing, you are pinged once
#### Scenario: A session stops to ask
- **WHEN** a session asks a question **THEN** the Master answers in its window, the task resumes; `mine: [answer]` keeps it yours
- **AND** `mine: [scope]` keeps one asked before the plan; the same words asked again are a new question
- **AND** a ticket the question names is read from the tracker and answered by its status; unreadable, the question is yours
- **AND** asked which of the ticket's own routes to take, it picks the one needing no right the session lacks, and says why.
  Where it could mean "switch" or "add beside", it decides as you would, sent back as a finding.
- **AND** before it asks you, it searches the plan, notes, decisions and code and answers what one settles, citing the file; else you
- **AND** a fact asked naming no searched source is answered "find it", never relayed ([judgement-resilience](../judgement-resilience/spec.md))
- **AND** at `SHIPPING` or `DEPLOY_CONFLICT` the answer goes under the ship or hand-off in `task_context.md`, which still stands
#### Scenario: The answer is a move the Master holds
- **WHEN** the answer is `ship` or `deploy`, `mine` keeps neither it nor its step, and the tree and drafts are as the Master read them
- **THEN** it presses the move as a human's press, through `FlowRules` and the pace count; a press no case allows is asked again, no stop
- **WHEN** the answer is any other move, one `mine` keeps, or the tree or drafts changed since the Master read them
- **THEN** nothing is pressed and the answer is relayed; after a change the next hand-back is read anew
#### Scenario: A plan in act
- **WHEN** `mine` is unset, the task opened in `plan` mode, or `mine` holds the plan's right (`plan` a task's first, `replan` each later)
- **THEN** it approves nothing and records the plan as read; the plan waits for your `approve-plan`
- **WHEN** a later plan holds and `mine: [plan]`, or a first plan and `mine: [replan]` **THEN** the Master approves it, no press asked of you
- **AND** a plan right `mine` keeps, handed by `act ABC-42 replan`, is the Master's on ABC-42 alone until `act ABC-42 replan back`
#### Scenario: A plan handed back with a question
- **WHEN** a session hands back `PLAN_PENDING` with a question, whatever `mine` holds
- **THEN** the review, not an answer without the plan, answers it; no verdict means one more ask, then you
- **AND** a `ready` verdict sends its findings first, then approves only where it may
#### Scenario: A plan or round no role could read
- **WHEN** every role fails to read a plan or round, or none reads it **THEN** the verdict is unread, not a question: nobody asked
- **AND** the session is told nothing and keeps its status; a plan stays `PLAN_PENDING`, its `approve-plan` yours, the Master's log names the cause
#### Scenario: A session asks for a permission
- **WHEN** it reports `outcome=permission`, stopped on a call its CLI denied
- **THEN** it is yours: no model grants a right; a repeat gets a new approach after three, the ninth is a runaway, yours
