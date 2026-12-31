# The package map
Every package of every module as it stands on disk, one line each; `PackagesTest` fails on a package or a row missing, or one over its limit.

| package | module | holds |
|---------|--------|-------|
| `flow` | core | the chart, reducer, rules and engine: which status allows what, whose turn |
| `flow/capability` | core | a verb's contract: `TaskAction`, `TaskCapability`, interceptors, outcomes |
| `flow/deploy` | core | the chart regions for deploy: phases, steps, pipeline, red causes |
| `flow/repo` | core | the chart regions for git, repository and request |
| `flow/role` | core | the chart's roles and points: arbiter, checker role, master phase |
| `flow/session` | core | the chart's session facts: stop kinds and holds, standing, human waits |
| `flow/source` | core | the reads the chart takes from the use cases: `CurrentOrigin`, `MergedRefresh` |
| `flow/view` | core | what a reader sees of a task: `TaskView`, attention, owner, phase |
| `port` | core | the interfaces the rules declare that no kind owns: store, events, presence, tracker workflow |
| `port/agent` | core | the agent runtime, its sandbox, session log, usage and tool-gate ports |
| `port/agent/mcp` | core | the MCP servers the seams name and what the CLI says of them: health, verdict |
| `port/agent/role` | core | the roles `AgentRuntime` extends: launch, provisioning, files, screen, transcript, words |
| `port/assistant` | core | the headless assistants and readers, their answers |
| `port/channel` | core | the channel driver port and what it carries |
| `port/codehost` | core | the code host port and its commands |
| `port/codehost/review` | core | the request notes port: requests awaiting review, a change, notes, a posted note, reactions |
| `port/host` | core | the host: processes, keep-awake, supervisor, startup checks, the data layout, the instance, the release feed |
| `port/host/layout` | core | the data layout's parts: task, scratch, record, code-review and marker paths, older placements |
| `port/reach` | core | what jagt's reach loss is told in |
| `port/telemetry` | core | the telemetry port, its typed event and the closed set of fields an event may hold |
| `port/terminal` | core | terminal, editor and session-host ports |
| `port/worktree` | core | worktree-facing ports: flow runner, build tools, line diff, specs, containers, processes |
| `protocol` | core | what crosses into jagt: tool messages, reads, hooks, schema |
| `protocol/debug` | core | the read-only debug reads' messages |
| `protocol/message` | core | the tool messages a session sends and their arguments |
| `protocol/plan` | core | the plan's parts: criteria, probes, repositories, judgements |
| `protocol/read` | core | the reads jagt asks a model for: round, review, ticket, retry policy |
| `task` | core | the task record, its status and the migrations of old records |
| `task/acceptance` | core | what the acceptance role leaves on a task: verdict, decline, question, ending |
| `task/deploy` | core | the deployment record, its conflicts, failed jobs and infra retries |
| `task/instruction` | core | what a task's session is told: the ledger of instructions and each one's delivery |
| `task/launch` | core | what a task is born from: request, name, routing question |
| `task/master` | core | what the Master leaves on a task: mode, rights, the record |
| `task/observe` | core | a fact read from outside: its coverage, its unread variant and the cause |
| `task/plan` | core | the plan gate, its artifacts and probes |
| `task/repo` | core | a task's repositories: remotes, branch strategy, trust, project config |
| `task/review` | core | review rounds, loop breaker and the merge-request facts |
| `task/session` | core | the session record, its wake and the ask stamp |
| `task/stop` | core | a stop on a task, its guard and triage |
| `task/ticket` | core | the tracker ticket a task carries and the facts read from the tracker |
| `task/text` | core | text and file helpers of the record: ANSI, atomic files, UTC time |
| `task/turn` | core | the turn on a task: steps, reports, human waits, what was told once |
| `task/usage` | core | spend of a task: tokens, model tier, cost per accepted task |
| `capability` | usecase | the verbs with no feature of their own: plan, scenarios, sweep, trust, git state guard |
| `capability/deploy` | usecase | deploy and revert: capability, runner, service |
| `capability/done` | usecase | done: the capability, retirement and finished artifacts |
| `capability/code` | usecase | open a task in the editor and its diff |
| `capability/repo` | usecase | attach and remove a repository |
| `capability/session` | usecase | focus, hand off, respawn and run a session |
| `capability/ship` | usecase | ship: capability, service, spec fold and merged guard |
| `capability/stop` | usecase | pause and lift a stop |
| `command` | usecase | what a human asks that no task owns, with no feature of its own: `GlobalCommand` and its placement |
| `command/builtin` | usecase | the verbs that start, resume or explain a task: do, resume, replies, scenario, help |
| `command/activity` | usecase | the activity report |
| `command/host` | usecase | commands about jagt itself: jobs, log, login, restart, run, supervise |
| `command/master` | usecase | the Master's commands and records |
| `command/stats` | usecase | stats and finished reports with their renderers |
| `command/workspace` | usecase | projects and worktrees as commands |
| `config` | usecase | the properties jagt reads from `jagt.yml` |
| `config/path` | usecase | the orchestrator root and the folders of a task's checkouts |
| `config/source` | usecase | `jagt.yml` read and resolved: `${VAR}`, `${file:}`, `JAGT__` overrides, the environment and files it reads |
| `config/declared` | usecase | the records declaring, for the schema, the keys only the environment reads |
| `config/source/keys` | usecase | the keys `jagt.yml` renamed or retired |
| `config/session` | usecase | the `jagt.yml` sections of how a session runs: agent, roles, worktree, autoplan, visualize, diagnose |
| `config/review` | usecase | the `jagt.yml` sections of review and verdict: code review, auto-review, the Master's arbiter, deploy |
| `config/outside` | usecase | the `jagt.yml` sections of what jagt reaches or tells outside: tracker, notifications, custom jobs |
| `config/home` | usecase | the install home of a jar run from `versions/<v>/`, and the files the jar carries into it |
| `config/role` | usecase | a role's definition, files, options, cases and session brief |
| `config/role/brief` | usecase | a role's session cases and session brief |
| `job` | usecase | unattended work with no feature of its own: `ScheduledJob` with its `BackgroundJob` and `TaskJob`, the points sweep |
| `job/scheduler` | usecase | `JobScheduler` and what runs one job: its run state, books, guarded run and the event of its start and end |
| `job/custom` | usecase | the jobs `jobs.custom` lists: each a cron, one headless call through `JobAssistant`, the last summary kept |
| `job/housekeeping` | usecase | the project clones and the orphan-worktree scan |
| `job/checker` | usecase | one checker role's jobs: check, decline, wait, records and prompts |
| `job/checker/rows` | usecase | how a flow's results decide the rows of an acceptance verdict |
| `job/checker/wiring` | usecase | the set of those jobs per installed checker, and what they share |
| `job/checker/workspace` | usecase | a checker's workspace offered as a request after a check, once the role turns it on |
| `job/conflict` | usecase | deploy-conflict jobs and the reads that end them |
| `job/deploy` | usecase | deploy checks, pipelines and infra retries |
| `job/host` | usecase | jobs about the install: keep-awake, the running-jar watch and the newer-release check |
| `job/master` | usecase | the Master's deploy, repo, ship and stop jobs |
| `job/codereview` | usecase | the code reviewer: jobs, its model role, checkout, panel, the read before a ship |
| `job/codereview/signals` | usecase | the ratings of its notes: likes, dislikes, resolutions, what the session answered |
| `job/codereview/request` | usecase | one request's read: ledger, subject, note poster, ship readiness |
| `job/codereview/request/head` | usecase | the request's head as read: its detached checkout and the diff lines a finding anchors to |
| `job/question` | usecase | the question a session stopped on, answered by the Master or stopped unowned |
| `job/reconcile` | usecase | what the reconcile job runs for a step's rerun, retry, restart or stop |
| `job/reconcile/exhausted` | usecase | a step whose policy ran out, told once: one error line, one mark, the head chip |
| `job/reconcile/turn` | usecase | the effect of a silent session turn and the relay that nudges it |
| `job/reconcile/usage` | usecase | what the usage limits say of a task: its rate-limit stop and end, and its budget stop |
| `job/reconcile/verification` | usecase | the verifying step's effect and the stop on a failure repeated on one tree |
| `job/review` | usecase | auto-review and the verify and your-move jobs |
| `job/idlesession` | usecase | which idle sessions end, and their ending |
| `job/telemetry` | usecase | one event per task state change and per check run, filtered once by the fields `jagt.yml` allow-lists |
| `job/session` | usecase | session liveness, wake, restart and watchdog jobs |
| `job/session/held` | usecase | the held starts and their resume |
| `job/stop` | usecase | stop reads |
| `job/refine` | usecase | the refine role's job, its settings, cursors and run |
| `job/refine/change` | usecase | a model's change for a check or a rule, and the replay that proves it on a past commit |
| `job/refine/proposal` | usecase | the classes the role keeps its items under, and the clusters and homes they make due |
| `job/refine/source` | usecase | each record the refine role reads, as items after a cursor |
| `job/triage` | usecase | the triage role's job, panel and failure |
| `job/usage` | usecase | usage-limit alerts, the job reading them, and the stop a limit reset ends |
| `job/tracker` | usecase | tracker intake and ticket close jobs |
| `job/tracker/event` | usecase | a task's configured tracker writes: the events that fire them, the post kept on the task and its send |
| `job/verdict` | usecase | the Master's verdict jobs and the answers they keep |
| `notify` | usecase | points routed to channels: `Notifications` and the points' watch |
| `notify/channel` | usecase | the channel drivers a route names, their posts, a channel's address, a model channel's settings, the check of their config and the channels dropped |
| `notify/delivery` | usecase | one delivery from admission to its settle: ledger, outbox, lanes, retry window, send gate, reports and the test probe |
| `notify/point` | usecase | the points a task stands at, each with the key of its standing |
| `notify/route` | usecase | the routes `jagt.yml` lists for a point and the message each route makes |
| `notify/template` | usecase | a message template's parsing, route conditions and route problems |
| `notify/template/sphere` | usecase | the placeholders a template fills from, each declared once with its sphere and read |
| `service` | usecase | state, config, commands and the task flow's shared work that no feature owns |
| `service/assistant` | usecase | assistant reads and their charged, kept and paid forms |
| `service/assistant/retry` | usecase | the paid read: asked again with what was wrong, every attempt charged |
| `service/assistant/prompt` | usecase | the words a command read and every host read are asked in, whichever driver asks |
| `service/delivery` | usecase | where a project ships by jagt: who ships, the branch push and the request's text |
| `service/deploy` | usecase | deploy targets and infra retries |
| `service/gate` | usecase | the tool gate: read lines, scopes and the verdict on a command |
| `service/gate/git` | usecase | a git line read as words: its push and its config write |
| `service/gate/hostcli` | usecase | a code-host CLI line read as words: what it may run as a read |
| `service/git` | usecase | git commands, states, worktrees, deploys and diffs |
| `service/launch` | usecase | starting a task: routing, placement, resume |
| `service/launch/pending` | usecase | the start's pending record, its file and its head chips |
| `service/launch/routing` | usecase | the routing rules a human can read and edit: one line a rule, newest wins; the routing reads' prompts |
| `service/journal` | usecase | the append-only records: stops, misses, presses and applied moves |
| `service/log` | usecase | jagt's own logs: rolling files, board url, debug and screen reads |
| `service/master` | usecase | what the Master reads: panels, briefs, decisions, brake |
| `service/plan` | usecase | plan approval, baseline, placement and probes |
| `service/presence` | usecase | session presence: ledger, probe, wakes, keep-alive |
| `service/project` | usecase | projects: cards, folders, setup, removal; the basic settings |
| `service/project/setting` | usecase | the line-wise writer of `jagt.yml` and its project blocks, keeping comments and layout |
| `service/reach` | usecase | the reach ledger and what writes it |
| `service/release` | usecase | the kept newer release and the switch of `current` to it |
| `service/repo` | usecase | repositories: remotes, departures, hostless ships, merged requests |
| `service/report` | usecase | status reports and their effects |
| `service/report/handback` | usecase | what a hand-back must meet to be let through: its due notes and the protected paths |
| `service/report/reply` | usecase | the replies a session's open step takes and the ones it refuses |
| `service/relay` | usecase | what a task's session is told: the relay, its starts and the one writer of `task_context.md` |
| `service/review` | usecase | review rounds: cadence, drafts, sweep |
| `service/round` | usecase | a review round: its record, reading, relay, brief and outcome |
| `service/role` | usecase | installed roles, their beans, settings and config origins |
| `service/role/folder` | usecase | the role folders under `roles/` and the definition each one stands for, as a chart role |
| `service/role/model` | usecase | the model roles a role module declares and which of them run |
| `service/scenario` | usecase | scenario sessions and windows |
| `service/session` | usecase | session hosting, lines, prompts and offered models |
| `service/stop` | usecase | per-task stops: trips, endings, lifts, round verdicts, announcements, policy |
| `service/stop/board` | usecase | the board-wide stop and its header chip |
| `service/task` | usecase | task views, facts, artifacts and finished tasks |
| `service/turn` | usecase | turns: relay, marks, standing, human wait recording |
| `service/turn/end` | usecase | what a turn's end tells the session: verdicts and the tree it ended on |
| `service/usage` | usecase | usage ledger, limits and wakes |
| `service/worktree` | usecase | worktree files, changes and bases |
| `service/worktree/briefing` | usecase | the brief a task's session reads in its worktree |
| `service/worktree/code` | usecase | a task's code read for the board: tree, file, search |
| `service/worktree/change` | usecase | whether a task's worktrees hold work, and their changes since base |
| `startup` | usecase | why the assembly must not start: validation and its checks |
| `startup/instance` | usecase | what a copy may not share with the live instance: its files, its host, a repository's lock |
| `startup/role` | usecase | the role checks of startup |
| `startup/config` | usecase | the check of `jagt.yml` as written: keys, numbers, projects |
| `adapter` | adapter | OS-free process and host plumbing: runner, executables, host, platform and toolchain checks |
| `adapter/agent` | adapter | the agent drivers' shared parts: wiring, session texts, hooks and endpoints |
| `adapter/agent/claude` | adapter | the Claude driver: its runtime and one class per role it plays |
| `adapter/agent/codex` | adapter | the Codex driver |
| `adapter/agent/hook` | adapter | the files Claude reads from a worktree (settings, hooks, admission) and its tool-gate envelope |
| `adapter/agent/log` | adapter | session logs and prices per agent |
| `adapter/agent/opencode` | adapter | the OpenCode driver |
| `adapter/agent/role` | adapter | role classes several drivers share, and the blind roles standing in where a driver has none |
| `adapter/agent/trust` | adapter | Claude's config directory and trust file, exposed to `stand` |
| `adapter/assistant` | adapter | the headless assistants, readers and replays |
| `adapter/assistant/reach` | adapter | MCP and local-model reach probes |
| `adapter/channel` | adapter | notification channel drivers |
| `adapter/codehost` | adapter | code host drivers: choice and the driver ports |
| `adapter/codehost/offline` | adapter | the drivers that reach no host: replay, none |
| `adapter/codehost/cli` | adapter | the code-host CLIs' shared parts: address, answers, branch tip |
| `adapter/codehost/cli/github` | adapter | the GitHub CLI and its commands |
| `adapter/codehost/cli/gitlab` | adapter | the GitLab CLI and its commands |
| `adapter/codehost/cli/gitlab/api` | adapter | the `glab api` commands, what they print and the deploy job they find |
| `adapter/codehost/command` | adapter | the command driver: a project's own commands |
| `adapter/codehost/notes` | adapter | the request notes drivers' shared parts: choice, command, offline |
| `adapter/codehost/notes/github` | adapter | the GitHub request notes driver |
| `adapter/codehost/notes/gitlab` | adapter | the GitLab request notes driver |
| `adapter/diagram` | adapter | the Mermaid parser behind the diagram check, run on GraalJS |
| `adapter/flows` | adapter | the scripted-flows runner and its Playwright driver |
| `adapter/linux` | adapter | Linux notifier, kitty driver and keep-awake |
| `adapter/macos` | adapter | macOS notifier, terminal drivers, keep-awake and supervisor |
| `adapter/replay` | adapter | a stand recording played back: runtime, sessions, moves, reads |
| `adapter/process` | adapter | the one owner of child processes: spawn, end each tree, reap, and `WindowReads` answering a window read as a `Reading`; exposed to `stand` |
| `adapter/instance` | adapter | the `instance start` and `instance stop` commands: one isolated copy by its folder and pid file |
| `adapter/host` | adapter | the machine jagt runs on: `SystemHost`, the one reader of host properties, and `Executables`; exposed to `stand` |
| `adapter/release` | adapter | the release feed drivers: GitHub releases, none |
| `adapter/telemetry` | adapter | the telemetry drivers: none, and the OTLP log body |
| `adapter/terminal` | adapter | the kitty base, editor driver, kitty options and the session-host base |
| `adapter/values` | adapter | `${file:}` and `JAGT__` for the keys Spring binds |
| `adapter/tmux` | adapter | tmux's commands and reads |
| `adapter/tmux/host` | adapter | the tmux session host: one class per window role, its sessions and window opening |
| `adapter/herdr` | adapter | herdr's API, home, listing, reads, socket and window stream |
| `adapter/herdr/events` | adapter | herdr's pushed pane events, followed per session and run as a reconcile |
| `adapter/herdr/host` | adapter | the herdr session host: its window hooks, tabs, panes and viewer |
| `adapter/tracker` | adapter | tracker drivers: file and Jira workflows |
| `adapter/worktree` | adapter | worktree-facing drivers: line diff, containers, processes, build tools, OpenSpec |
| `adapter/worktree/compose` | adapter | the compose driver's projects, shims and stacks |
| `surface/agent` | surface | what a session calls into: hooks, prompts, gates, reports |
| `surface/board` | surface | the board's HTTP: API, projects, interactions, event stream |
| `surface/board/auth` | surface | the board's login: the `auth` seam's properties, start check, security chains and CSP |
| `surface/board/auth/attempts` | surface | the board's login attempts: per-peer back-off, the login audit line, the password outcome events |
| `surface/board/files` | surface | what the board is served from: the jar's copy or `board.dir`, the user's i18n overlay, the manifest MIME |
| `surface/board/filter` | surface | what stands in front of the board's requests: the chains for refused requests and the agent door, the strict firewall, origin, aborted connections |
| `surface/board/terminal` | surface | the Session tab's live terminal: the WebSocket a window's output goes out on and a human's keys come in |
| `surface/board/task` | surface | per-task board endpoints and the palette's tiers |
| `surface/mcp` | surface | the MCP endpoint: controller, protocol service, registry, handlers |
| `surface/mcp/refusal` | surface | how a tool refuses and answers, who may call: caller scope, tokens, failure, refusal, JSON-RPC replies, tool results |
| `surface/mcp/tools` | surface | the MCP tool groups, each declaring its own scope |
| `surface/ui` | surface | the console banner, failure page and startup failure |
| `surface/ui/log` | surface | log archives and rolling, the port guard, task alias feed and filter |
| `stand` | stand | the Blood Games harness: runs, scripts, engines, host stubs, evidence |
| `stand/adversary` | stand | a model plays a wrong act into each turn of an honest recording; the schedule row replaying it |
| `stand/invariant` | stand | what a finished run must never show: the checks over its records |
| `stand/mutation` | stand | the mutation book and its rewrites of a task |
| `stand/realwork` | stand | the emulated real-work run: its case corpus, read beside the example projects' seed trees ([0299](../decisions/0299-an-emulated-real-work-run-stands-beside-the-stand.md)) |
| `stand/realwork/home` | stand | one case on one track: its home (projects as local repositories, tickets, the track's starter), its run, the board's reads and its record |
| `stand/realwork/live` | stand | a live run's human and its watch of the board: the stand acts as the human and ends on a finish file or a wall limit |
| `stand/replay` | stand | a run's recording and the snapshots it replays from |
| `guard` | guard | `GuardMain`, `Guards` and `BashCall`: the contributor guards' entry, its registry and the one JVM judging a Bash call |
| `guard/check` | guard | one class per guard over the parsed call: poll loop, shared kill, change-directory delete, tracked write, read-first, reviewer |
| `guard/shell` | guard | the reader: a command text into statements, words, redirects, heredoc bodies and the program a wrapper hides |
| `guard/tree` | guard | where a file lives: its tree, branch and rule doc, the read record of a session and the files git tracks |
| `guard/write` | guard | what each program family writes: a redirect, `sed -i`, `git`, a Python or a copy, read from the parsed statement |
| `(root)` | backend | the application, its wiring and the one isolation of state writes |

### Over ten classes
A partner that cannot move without widening keeps its package whole until its partners move; a one-class package folds into its parent.

| package | why |
|---------|-----|
| `flow` | package-private `Fact`, `Landing`, `Phases` and `RegionRole` are partners of `TaskChart` and `TaskReducer` |
| `protocol` | the codec of the message and read records here and in `message/` and `debug/` is public for those sub-packages |
| `service` | package-private `TaskNotes` and `WorktreeSandbox` tie `HandBack`, `AgentSessions` and their readers |
| `service/master` | `MasterPanel` is built with the public `RoundQuotes` and `RoundFacts`, which a job's fake builds from outside |
| `service/git` | one feature, no sub-kind; package-private `GitStates` belongs to `RepositoryReads`; the split classes of `GitDeploy`, `GitRevert`, the worktree reads and the orphan scan are package-private partners |
| `adapter/agent` | `SessionHooks`, `SessionTexts` and `TranscriptEntries` are public for the Claude driver in `claude/`; the other drivers' shared files stay here |
| `stand` | one harness: runs, engines, host stubs and evidence; its split is open |
| `stand/invariant` | checks of one feature, no sub-kind; package-private `StateFiles` is shared by them |
| `adapter/assistant` | package-private `HeadlessClaude` and `HeadlessOpenCode` tie the assistants and readers built on them |
