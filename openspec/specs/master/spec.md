# master Specification

## Purpose
Holds the Master, the headless reader judging each round and acting in act; read it before changing what it judges or presses.

## Requirements
### Requirement: The Master is a headless run per role, not a window
One headless run per brief role SHALL read each round in the worktrees and present `agent.sandbox.allowWrite` dirs, loading no worktree setting. jagt
SHALL store each answer with the hand-back it asked about (`MasterReview`), `master-review.md` only its rendering; a round SHALL cost one heavy read
per role, charged as `master`, later roles reading the cached round; its 12th tool call tells it once to answer now.
#### Scenario: What a role may call
- **WHEN** a role reads **THEN** read-only git, `-C` naming a worktree, plain words, option by option, `--no-ext-diff --no-textconv`
- **AND** the brief names `ReadVerbs`' programs alone; Read, Grep and Glob take absolute worktree paths, never `cd`; each denial is logged per kind;
  only the MCP tools `allowed-tools` names, it writes nothing; jagt refuses any other call, your allow rules included (`ReadGate`)
#### Scenario: A round read before you look
- **WHEN** `roles.master.mode` is `judge` **THEN** each round is read into the worktree's `master-review.md` and nothing is pressed; a verdict
  answers only the hand-back it was asked about, however late it is written; a file jagt did not write answers none
- **WHEN** it is under review **THEN** the chip says `master review` and nothing asks you; the session was told to end its turn
#### Scenario: Which roles read, and on what model
- **WHEN** a role's row names a `model` **THEN** it runs on it; blank keeps `roles.master.model`
- **WHEN** the diff touches none of a role's `applies` globs, only paths its `!` globs name, or its `unless` names a role that is on
- **THEN** a `# skipped` line names its reason and replaces its read; unread paths, no role left, or no code host, read every role
- **WHEN** a role has `applies` globs **THEN** the round quotes it only the file diffs under them; one matching none is quoted no diff, told so
- **WHEN** a session hands back a round **THEN** its `<self_review>` reads it first, then the Master by the same roles unless its brief names others
### Requirement: The Master judges by a brief
The Master SHALL judge by `roles.master.brief`, else the first that exists of `roles/master/brief.md` and `roles/master/brief.md.dist`
(`MasterBriefs.file`); a named brief missing SHALL refuse the start.
#### Scenario: No brief copied
- **WHEN** no brief is copied **THEN** the shipped one judges
### Requirement: The human's own word stands over the Master
Every read SHALL quote the human's own words to the session (`AgentTranscript.humanSaid`), messages queued mid-turn included, overruling any decision
taken for them ([0010](../../../docs/decisions/0010-the-humans-own-word-stands-over-the-master.md)). A quote of theirs the read lacks SHALL be theirs
to confirm, never a ground to decide.
#### Scenario: The human's words
- **WHEN** the human types "keep the remap" mid-turn **THEN** `humanSaid` and `read_transcript` carry it; a failed read stops the round
- **WHEN** a session quotes the human and `<human_said>` lacks the quote **THEN** the Master decides nothing and asks the human
### Requirement: In act the Master moves for you
With `roles.master.mode: act` the Master SHALL ship a `ready` round once its verification passed, approve a holding plan as `approve-plan`
does, and answer a question. It SHALL press `add-repo` for a repository a session asked for (`MasterRepoJob`) and deploy a `REVIEWED` or `APPROVED`
task once (`MasterDeployJob`). It SHALL deploy nothing while checks nobody ran stand. It SHALL decide a stop for a suspected loop
([task-stops](../task-stops/spec.md)).
#### Scenario: What it presses in act
- **WHEN** a write is drafted or a loop suspected **THEN** it presses `approve-post` or decides the stop unless `mine: [approve-post]`, `mine: [lift]`
- **WHEN** a task reaches `REVIEWED` or `APPROVED`
- **THEN** it deploys unless `mine: [deploy, revert]`, never reverts; `[]` hands it the press, an unset `mine` read live keeps every step
- **WHEN** the press is refused, as a deploy of ABC-42 with no commit beyond dev, or ends with the outcome NOTHING
- **THEN** one WARN names the task, the verb and the cause, no ERROR; the other tasks of the tick are still served
- **WHEN** a hand-back has nothing new to ship: branch pushed unchanged, nothing uncommitted, no replies drafted, a request recorded
- **THEN** it waits on the request's checks (`CI_POLLING`), the next read lands `REVIEWED`, the Master deploys; unpushed or uncommitted work is due
- **WHEN** its pre-ship read is pending, the replies drafted are held and `mine: [reply]`, or nothing is new and no request is recorded
- **THEN** it presses nothing, the task waits, its read presses once, a standing cause logs once; no `reply` in `mine` stops it `UNOWNED`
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
- **THEN** it runs as a human's press, stamped the Master's; a verb `mine` names, as `mine: [done]`, is refused with `ACTION_NOT_AVAILABLE`
- **AND** `mine: [merge, accept]` keeps jagt's own requests outside a task and an acceptance verdict disputed twice yours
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
### Requirement: Instructions never land inside your line
A nudge SHALL wait while the human types in the window; one left in the input SHALL get Enter again, three times at most, then be reported failed, and
five more while idle, per turn. It SHALL name no author. Waits: `agent.submitWait`, `agent.draftPoll`.
#### Scenario: You are typing
- **WHEN** instructions arrive mid-line **THEN** they wait for your line; a nudge left in input gets Enter again, after three it fails; yours, never
### Requirement: Only blocking, wrong and unproven stop a round
A plan or round SHALL be ready unless a finding is blocking, wrong or unproven, the last a `show:` request. Only correctness or a stated requirement
SHALL stop one; wording, glossary and style SHALL be noise. Advice SHALL be a `#` line in `master-review.md`. Its findings SHALL go back to the
session, in any mode, and the task to `IN_PROGRESS`, until the round ceiling stops it; a finding is the same by file, anchor and kind
(`MasterDecisions`).
#### Scenario: Only advice is ready, a bug test red for another reason is not
- **WHEN** findings are only unguarded, noise or an unproven premise **THEN** the round is ready
- **WHEN** a bug fix's test fails before the fix, but not with the signal the report names **THEN** it is wrong, not ready
#### Scenario: A round is not ready
- **WHEN** a plan or round has a blocking, wrong or unproven finding
- **THEN** the fix is read anew; one with an earlier round's file, anchor and kind goes back `[repeat]`, reworded or not
- **AND** a round of only repeats is a round like any, toward the ceiling that stops the task for you, never a question
- **AND** a verdict `ready` beside such a finding is refused in the turn ([judgement-resilience](../judgement-resilience/spec.md))
- **AND** a plan review returns every finding in one round; a plan still holding findings after its second round is one question to you
- **AND** the session fixes every instance its diff holds of a finding's pattern, not only the one cited
#### Scenario: A skipped check or an unasked removal
- **WHEN** a round skipped the acceptance check **THEN** it is not ready, or a question where it cannot be
- **WHEN** it removes an endpoint or version unasked **THEN** it is a question
#### Scenario: A side change
- **WHEN** a fix in a file ABC-42 changes is named on a `side-change:` line of `task_notes.md` **THEN** it is no `unasked scope`
- **WHEN** one is unnamed, or elsewhere and fixing no gap stopping the build or checks **THEN** it is `unasked scope`
### Requirement: A verdict rests on proof
The Master SHALL read `task_request.md` first, the ticket beside it and the diff, or a `PLAN_PENDING` task's `plan.md` in one read
(`MasterPanel.plan`). The request's named source of truth SHALL be the yardstick; a request-ticket conflict is a question for the human. It SHALL
prove each premise by a run, never from the author; an unread ticket proves nothing. A diff under 100000 characters SHALL be quoted whole. Past it,
each repository gives totals, whole file diffs in path order, `omitted:`.
#### Scenario: A finding it cannot prove, or the session disputes
- **WHEN** it cannot prove one **THEN** it asks the session to `show:` it, settling nothing
- **WHEN** it disagrees **THEN** it writes `disputed:` with evidence in `task_notes.md`; proven, it reopens even a settled decision
#### Scenario: The diff is past the cap
- **WHEN** ABC-42's diff passes it **THEN** git is read only to it, and the quote names the files and lines it leaves out
#### Scenario: A round follows a reviewed round
- **WHEN** an earlier round's commit is still an ancestor of HEAD **THEN** it quotes the diff since it, capped, and the whole diff's per-repo stat
- **WHEN** ABC-42 has no earlier reviewed round, or a rebase or reset removed its commit **THEN** the whole diff is quoted
- **AND** each reviewed round keeps its per-repo commit in `master-rounds.json`; the review key still digests the whole diff
#### Scenario: A ticket and a request both exist, or conflict
- **WHEN** ABC-42 has a ticket and a `task_request.md` **THEN** the plan and diff reviews quote both, the request first
- **WHEN** the request asks what the ticket forbids **THEN** the verdict is a question for the human
#### Scenario: The request names a source-of-truth document, and a review meets a point of it
- **WHEN** `task_request.md` names `docs/v3.md` as the source of truth
- **THEN** `plan.md` links each criterion to a section of it, and a dropped criterion is one that document holds
- **WHEN** a review needs a point of the named document **THEN** it reads its entry file and only the linked sections, never the whole document
### Requirement: A settled decision holds across rounds
`master-decisions.md` SHALL hold what earlier rounds settled; a read SHALL quote every list capped, with its total or folded count.
#### Scenario: An earlier round settled something
- **WHEN** a later reviewer meets it **THEN** only a blocking reason reopens it
- **WHEN** a list passes its cap **THEN** the quote keeps the newest 40 decisions, 50 prompts, the head of notes and plan, 20 repositories
### Requirement: A task's work stays in the task
Work a task needs SHALL be done in it, on its own branch, and the Master SHALL open no task: work its answer names as a new task opens nothing, the
session told only you open a task. A repository the task lacks is asked for and attached, never opened as a task:
[repo-attach](../repo-attach/spec.md#requirement-a-running-task-gains-a-repository).
#### Scenario: The Master's answer holds a `do` line
- **WHEN** in `act` it answers a session naming `do proj drop the old keys` as a new task **THEN** no task opens; the session does it itself
### Requirement: A base-only move keeps the verdict
`MasterPanel.review` SHALL keep the last verdict, not ready too, while the hand-back keeps the inputs it read: own diff identifier
(`DiffReads.ownDiffId`), report kind, a digest of human lines, notes and probes, and the ticket's digest, no input while unread. It answers the
hand-back in front; a question, an unread round or an untracked file is never kept. Any file's change moves the key.
#### Scenario: An unchanged hand-back is not reviewed twice, a changed one is
- **WHEN** ABC-42 is rebased onto a moved base, hands back `no_changes` again, or follows a restart, over the same inputs
- **THEN** no role reads it; the last verdict stands, and none reads a hand-back whose pre-ship read is pending
- **WHEN** ABC-42 is handed back with its own change, a new report kind, human line, note or ticket text **THEN** each role reads again
#### Scenario: A verdict that could not be stamped again
- **WHEN** the last verdict of ABC-42 stands but stamping it for the hand-back in front fails, or ABC-42's worktree was removed
- **THEN** no role reads the round again, and the Master job's outcome names the failure, or is `Gone`
### Requirement: `act` stops itself after three bad endings
Three tasks in a row the Master moved in `act` ending silent, in a deploy conflict or reverted SHALL stop `act` (`MasterBrake`).
Each open task no stop holds SHALL stop `UNOWNED`; both hold across restarts until your `act`. A silence counts after its own last move;
a deploy resets the count, a restart not.
#### Scenario: Three tasks it moved end badly in a row
- **WHEN** the third is stamped silent, conflicts on deploy or is reverted **THEN** it judges, ABC-42 stops `UNOWNED`, till the header's `act stopped`
- **AND** a strike counts when the Master ships ABC-42 and its session falls silent, none where you converse in its window and it idles
### Requirement: Every Master step is seen in the role's log on the board
The Master's steps SHALL be lines of its feed, shown by the board's
[role log](../board/spec.md#requirement-every-enabled-model-roles-log-opens-in-the-boards-pane). Each start rolls `jagt-master.log` into `.1`.
#### Scenario: You want to know why a window opened or closed
- **WHEN** the Master answers, asks, returns, starts, ships, deploys or stops `act`
- **THEN** the Master's log shows it with the task, and an answer with its question and decision
### Requirement: A file the plan does not list is advice, never a stop
The Master SHALL quote each file in `<plan_scope>` in a finding of severity `noise`, one per file, and `plan lists no files` as one such finding.
Such a finding SHALL be advice, a `#` line of `master-review.md`: it never stops a round and never refuses `ready`
([`Only blocking, wrong and unproven stop a round`](#requirement-only-blocking-wrong-and-unproven-stop-a-round)).
Whether the file is unasked scope stays the `unasked scope` pattern's, judged from the ticket and the diff.
#### Scenario: A diff touching an unlisted file
- **WHEN** a round's diff changes a file the plan's `## Files` section does not list and the change does what the ticket asks
- **THEN** the verdict is `ready` and `master-review.md` carries the file as advice
