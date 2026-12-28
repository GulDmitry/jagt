## MODIFIED Requirements

### Requirement: `act` stops itself after three bad endings
Three tasks in a row the Master moved in `act` ending silent, in a deploy conflict or reverted SHALL stop `act` (`MasterBrake`), and each open
task no stop holds SHALL stop `UNOWNED`, ended by your `act`. A silence counts after its own last move; a deploy resets the count, a restart not.
#### Scenario: Three tasks it moved end badly in a row
- **WHEN** the third is stamped silent, conflicts on deploy or is reverted
- **THEN** it only judges, across restarts, until you press the header's `act stopped`; ABC-42 at work stops `UNOWNED` until then
- **AND** a strike counts when the Master ships ABC-42 and its session falls silent, none where you converse in its window and it idles

### Requirement: In act the Master moves for you
With `roles.master.mode: act` the Master SHALL ship a `ready` round once its verification passed, approve a holding plan as `approve-plan`
does, and answer a question. It SHALL press `add-repo` for a repository a session asked for (`MasterRepoJob`) and deploy a `REVIEWED` or `APPROVED`
task once (`MasterDeployJob`). It SHALL deploy nothing while checks nobody ran stand. It SHALL decide a stop for a suspected loop
([task-stops](../task-stops/spec.md)).
#### Scenario: What it presses in act
- **WHEN** a write is drafted or a loop suspected **THEN** it presses `approve-post` or decides the stop unless `mine: [approve-post]`, `mine: [lift]`
- **WHEN** a task reaches `REVIEWED` or `APPROVED`
- **THEN** it deploys, never reverts, unless `mine: [deploy]`; `[]` hands it the press, an unset `mine` read live keeps every step
- **WHEN** the press is refused, as a deploy of ABC-42 with no commit beyond dev, or ends with the outcome NOTHING
- **THEN** one WARN names the task, the verb and the cause, no ERROR; the other tasks of the tick are still served
- **WHEN** a hand-back has nothing new to ship: branch pushed unchanged, nothing uncommitted, no replies drafted, a request recorded
- **THEN** it waits on the request's checks (`CI_POLLING`), the next read lands `REVIEWED`, the Master deploys; unpushed or uncommitted work is due
- **WHEN** its pre-ship read is pending, the replies drafted are held and `mine: [reply]`, or nothing is new and no request is recorded
- **THEN** it presses nothing and the task waits; the read recorded makes it press once; a standing cause logs once
- **WHEN** the replies drafted are held and `mine` keeps no `reply` **THEN** the task stops `UNOWNED` naming `reply`
- **WHEN** the Master presses `ship` on ABC-42 at `VERIFYING` **THEN** `FlowRules` declines it until the run passed; your own `ship` goes through
- **WHEN** the task carries `unverified: [lint]` and no pipeline read on its head is green
- **THEN** neither the Master nor `deploy.onApproval` deploys it; a green read releases it, and your own `deploy` is the acceptance
- **WHEN** replies are drafted **THEN** it ships or holds as P1 to P5 and B1 of [review-actors](../review-actors/spec.md) say, by no rule of its own
#### Scenario: A verdict stands over ticks
- **WHEN** a verdict stands **THEN** `MasterReaction.react` alone decides what the Master does about it
  ([0378](../../../docs/decisions/0378-a-masters-reaction-to-a-standing-verdict-is-one-pure-function.md)), the jobs only execute it
- **WHEN** a verdict is read again on a later tick **THEN** the Master acts on it at most once per round; a ready ship is retried until it ships
- **WHEN** you keep a gate, the plan gate or `mine: [ship]` **THEN** no reaction of the Master presses it and the round it read is yours
- **WHEN** a verdict is unread **THEN** the Master moves no status and leaves the round to you; a round it read and may move on stays its card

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
- **AND** the session is told you read the round, naming `roles.master.mine`; a plan is read as ever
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
- **AND** before it asks you, it searches the plan, notes, decisions and code and answers what one settles, citing the file; else it stops `UNOWNED`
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
- **WHEN** it reports `outcome=permission`, stopped on a call its CLI denied, or asks a question with no text, and `mine` keeps no `answer`
- **THEN** no model grants a right: the task stops `UNOWNED` naming `answer`; a repeat gets a new approach after three, the ninth stops it too
