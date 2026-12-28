# Specifications

What jagt does, one capability per row: read a spec when its Purpose matches the task.
Why is in the [decisions](../../docs/decisions/README.md), the words in the [glossary](../../docs/rules/glossary.md),
the ideology in the [principles](../../docs/principles.md), the code each capability governs in the [index](governs.md).

## Tasks and their flow

| capability | Purpose |
|------------|---------|
| [task-flow](task-flow/spec.md) | Holds a task's statuses, the actions each allows and where each outcome leads; read it before changing a status or a move. |
| [task-writes](task-writes/spec.md) | Holds how a stored task and a data file are written; read it before adding a write of either. |
| [task-start](task-start/spec.md) | Holds how a task starts: its branch, worktree and plan gate; read it before changing what a start cuts or keeps. |
| [statechart](statechart/spec.md) | Holds the statechart engine's contract, Harel and SCXML semantics; read it before changing the engine or a chart's rules. |
| [task-stops](task-stops/spec.md) | Holds what stops a task suspected of looping and what ends the stop; read it before changing a stop or a lift. |
| [tracker-events](tracker-events/spec.md) | Holds what jagt writes to the tracker as a task goes and how a person approves it; read it before adding a tracker event or a tracker write. |
| [unattended-work](unattended-work/spec.md) | Holds what jagt does unasked, its polls and jobs; read it before adding a job or changing a cadence. |

## Attention

| capability | Purpose |
|------------|---------|
| [attention](attention/spec.md) | Holds whose move it is, what interrupts and what each clock means; read it before changing a badge, an owner or a clock. |
| [notification-routing](notification-routing/spec.md) | Holds which facts jagt tells, to which channel and once; read it before adding a notification point or a channel. |

## Board

| capability | Purpose |
|------------|---------|
| [board](board/spec.md) | Holds what a card shows and the surface it is drawn on; read it before changing how the board draws a task or a mark. |
| [board-app](board-app/spec.md) | Holds the board as an app of its own, its assets and catalogs; read it before changing how the backend serves the board. |
| [board-workspace](board-workspace/spec.md) | Holds the task list, the open task beside it and the header; read it before changing a row, a tab or the header. |
| [board-verbs](board-verbs/spec.md) | Holds which verbs a card offers and how a command reaches the core; read it before adding a verb or a command. |
| [board-diff](board-diff/spec.md) | Holds the Diff and Code tabs reading a change and a worktree, and a plan's folded sections; read it before changing how the board shows code or plans. |
| [board-judgement](board-judgement/spec.md) | Holds what the board shows of a judged task's evidence, trust, log and orphans; read it before changing those views. |
| [board-settings](board-settings/spec.md) | Holds the settings dialog behind the gear and what the browser keeps; read it before adding a setting or a section. |
| [board-security](board-security/spec.md) | Holds the board's login, origin checks and headers against a hostile peer; read it before changing auth or a public path. |
| [oidc-login](oidc-login/spec.md) | Holds who may log in to the board through OpenID Connect; read it before changing the oidc mode or its settings. |

## Sessions

| capability | Purpose |
|------------|---------|
| [instruction-ledger](instruction-ledger/spec.md) | Holds how a task keeps the instructions its session owes and renders `task_context.md`; read it before changing a relay or that file. |
| [runtime](runtime/spec.md) | Holds how jagt runs agent sessions, their terminals, hooks and leftovers; read it before touching a terminal or a process. |
| [session-host](session-host/spec.md) | Holds which session host keeps the agents running, chosen by a key; read it before changing tmux or herdr handling. |
| [session-stream](session-stream/spec.md) | Holds the Session tab's live terminal, its output, keys and size; read it before changing how a window reaches the board. |
| [session-brief](session-brief/spec.md) | Holds what the brief asks of a session and each switch the human turns on; read it before changing the brief or a switch. |
| [cold-prompts](cold-prompts/spec.md) | Holds how a prompt to a session idle past its cache goes to a fresh one; read it before changing how jagt wakes a session. |
| [protocol](protocol/spec.md) | Holds every message crossing into jagt and its validation at the door; read it before changing a message, a schema or a tool. |

## Master

| capability | Purpose |
|------------|---------|
| [master](master/spec.md) | Holds the Master, the headless reader judging each round and acting in act; read it before changing what it judges or presses. |
| [cases](cases/spec.md) | Holds the cases saying what jagt may send a session and the Master may do; read it before adding a step or a relay. |
| [judgement-resilience](judgement-resilience/spec.md) | Holds how jagt holds a model's answer steady across runs; read it before changing an eval, a judge or a role's brief. |

## Review and acceptance

| capability | Purpose |
|------------|---------|
| [review](review/spec.md) | Holds how a review round is relayed, answered and drafted, and a request taken over; read it before changing a round. |
| [review-actors](review-actors/spec.md) | Holds who acts and posts under which identity on a request, per moment and key; read it before changing who answers a note. |
| [code-review](code-review/spec.md) | Holds the code reviewer role: its reads, notes, bot answers and ratings; read it before changing what it reads or posts. |
| [refine](refine/spec.md) | Holds the refine role: the scheduled job collecting what the records say; read it before changing its sources, cursors or settings. |
| [refine-change](refine-change/spec.md) | Holds how the refine role writes and proves a change for a check, a rule, a skill or a brief; read it before changing its replay or its model call. |
| [refine-requests](refine-requests/spec.md) | Holds how the refine role opens a request and settles it; read it before changing a draft, a description or a settling. |
| [acceptance](acceptance/spec.md) | Holds the headless check of a deployed change against its ticket; read it before changing the acceptance role or its verdict. |
| [acceptance-probes](acceptance-probes/spec.md) | Holds a plan's tagged criteria and the typed probes jagt runs for them; read it before changing what a plan declares or VERIFYING runs. |
| [acceptance-workspace](acceptance-workspace/spec.md) | Holds the folder acceptance keeps its scenarios, steps and flows in; read it before changing what acceptance reads or writes there. |

## Git and deploy

| capability | Purpose |
|------------|---------|
| [git](git/spec.md) | Holds shared-branch writes, commits, ships, worktree hooks and multi-repo tasks; read it before changing any git write. |
| [git-trust](git-trust/spec.md) | Holds how git runs only the config and hooks the human trusted; read it before changing what git runs with credentials. |
| [repo-attach](repo-attach/spec.md) | Holds how a running task gains or loses a repository; read it before changing add-repo, remove-repo or a closed request. |
| [revert](revert/spec.md) | Holds the undo of a deploy and the conflict it can leave; read it before changing revert or the deployment record. |
| [deploy-check](deploy-check/spec.md) | Holds when a deploy stands: its pipeline, its checker and a red deploy; read it before changing a deploy read or a code host. |
| [deploy-on-approval](deploy-on-approval/spec.md) | Holds how an approved request deploys itself once and how a human withholds a deploy; read before changing deploy.onApproval or a withheld action. |
| [infra-wait](infra-wait/spec.md) | Holds what jagt waits out instead of asking, a pipeline dead on infrastructure; read it before changing a retry or a wait. |
| [release-artifacts](release-artifacts/spec.md) | Holds what a release publishes beside the jar and how it installs; read it before changing a release asset or the installer. |

## Platform

| capability | Purpose |
|------------|---------|
| [platform](platform/spec.md) | Holds what jagt asks of its machine and never takes from it; read it before adding an OS driver or a machine setting. |
| [supervisor](supervisor/spec.md) | Holds the driver that keeps the staged jar running and restarts it; read it before changing the supervisor or its port. |
| [startup](startup/spec.md) | Holds what a start checks and refuses and where configuration lives; read it before adding a key or a startup check. |
| [config-keys](config-keys/spec.md) | Holds how a `jagt.yml` key is checked and carried: unknown, retired and renamed keys; read it before adding, renaming or retiring a key. |
| [agent-seams](agent-seams/spec.md) | Holds which model and agent CLI a session or a read runs on; read it before adding a model, a CLI or a local endpoint. |
| [project-setup](project-setup/spec.md) | Holds how a repository becomes a project and its settings change on the board; read it before changing the project form. |
| [readiness](readiness/spec.md) | Holds the probes a container platform asks before sending traffic; read it before changing readiness or liveness. |
| [server-environment](server-environment/spec.md) | Holds jagt's image, the organisation's image and the server setup; read it before changing the image or a server volume. |
| [shutdown](shutdown/spec.md) | Holds what a stop of jagt leaves for the next start; read it before changing how jagt ends its sessions on stop. |
| [instances](instances/spec.md) | Holds how several jagt instances run at once without sharing a file, a port or a repository; read it before changing a path or a port. |
| [guards](guards/spec.md) | Holds what a refusal leaves on its task, what each guard stops and where a session may write; read it before changing a guard. |
| [archives](archives/spec.md) | Holds how jagt's logs roll and what a done leaves in its snapshot and the archive; read it before changing a log's roll or the archive's bound. |
| [debug-reads](debug-reads/spec.md) | Holds how a running jagt is read from outside and never changed; read it before adding a debug read or widening one. |

## Cost

| capability | Purpose |
|------------|---------|
| [usage-limits](usage-limits/spec.md) | Holds what the agent CLI's subscription used, shown and told; read it before changing a limit read or a wake. |
| [unpriced-cost](unpriced-cost/spec.md) | Holds how a cost jagt cannot price counts as a lower bound, and what a shipped task cost; read it before changing a price, a booking or a cost figure. |

## Specification and engineering

| capability | Purpose |
|------------|---------|
| [principles](principles/spec.md) | Holds the ideology every change to jagt keeps; read it before proposing a new mechanism, term, decision or check. |
| [spec-changes](spec-changes/spec.md) | Holds the spec change a task adds and how jagt gates and folds it; read it before changing a hand-back or a ship's fold. |
| [engineering](engineering/spec.md) | Holds every gate of jagt's engineering practices and its check; read it before adding, loosening or removing a gate. |
| [test-gates](test-gates/spec.md) | Holds the gates every test run passes: standard, time limit, coverage floor and mutants; read it before adding or loosening a test gate. |
| [board-test](board-test/spec.md) | Holds what isolates a board test from live jobs and shared state; read it before adding a board test or a job the board context schedules. |
| [test-selection](test-selection/spec.md) | Holds how `testsFor` derives the tests a change runs; read it before adding a source set, a module or a path kind to it. |
| [fitness](fitness/spec.md) | Holds every automated fitness function declared in fitness.yml; read it before adding a rule or changing a threshold. |
| [stand-engines](stand-engines/spec.md) | Holds where the stand starts jagt and the restarts it applies; read it before changing a stand engine or its timings. |
