# Architecture
The map: **what kinds of thing jagt has, and where a new one goes.** Rules: [`AGENTS.md`](AGENTS.md); behaviour: [`openspec/specs/`](openspec/specs/).

Every path below is a package under `dev.jagt.orchestrator`, inside `orchestrator-backend/` — where `gradlew` lives, **not** the root: `flow/` is
`orchestrator-backend/core/src/main/java/dev/jagt/orchestrator/flow`. Status is on the map: *built* means built; fix a stale row, never delete it.
## The kinds
Anything that runs, tells, decides, or is done to a task is one of the **kinds**: one interface — in `port/` when
something outside implements it, in `flow/` when it speaks the table's words — one registry, one folder of
implementations. **If something fits no kind, the kind is missing. Add a kind, never an exception.**

| kind | its one job | state | standard it follows · check pinning it |
|------|-------------|-------|------|
| `task/` | the task record and everything it is made of, its `TaskStatus` too | built — `service/StateService` writes it to `state.json`; `service/launch/PendingStarts` keeps a start in `pending-starts.json` until its task is written | ISO/IEC 25010 recoverability: atomic writes, state read across a minor, a cut-short start kept · `StateServiceCompatibilityTest`, `TaskLauncherPendingStartTest` |
| `flow/` | which status allows what, where each outcome leads, whose turn | built — `TaskChart` (an instance `FlowWiring` composes from the roles, as are `TaskReducer`, `Checkers` and `FlowRules`; regions, each drawn in `docs/task-<region>-chart.md` as `TaskChartTest` renders it, the lifecycle's in [`docs/task-chart.md`](docs/task-chart.md): lifecycle, [stop](docs/task-stop-chart.md) (its way out), [plan](docs/task-plan-chart.md) (the gate), [report](docs/task-report-chart.md), [turn](docs/task-turn-chart.md), [deploy](docs/task-deploy-chart.md), [session](docs/task-session-chart.md) (its signs), [git](docs/task-git-chart.md) (trust), [repo](docs/task-repo-chart.md) (the repository request), [request](docs/task-request-chart.md) (the review requests), [checks](docs/task-checks-chart.md) and [approval](docs/task-approval-chart.md) (what a read said), [infra](docs/task-infra-chart.md) (the re-runs), [acceptance](docs/task-acceptance-chart.md) (its read, pass and round), [master](docs/task-master-chart.md) (what the Master left), plus derived lazy `ask` and `acceptance beneath a read`), `TaskOffers` (derived lazy regions for the task's facts, and one self-loop edge per offered action), `FlowRules`, `FlowEngine`, `FlowReports`, `Turns`, `Move` | hexagonal centre, one state machine owning every status · `RingsFitness`, `FlowDoorsFitness` |
| `capability/` | one thing that can be done to a task | built — a class per verb | command pattern, one class per verb · `KindsTest` |
| `job/` | work that runs with nobody watching | built — `BackgroundJob`, `JobScheduler`, every job and what only jobs use; the progress of every in-flight step is decided by `flow/Reconciler` and run by `job/reconcile/ReconcileJob` alone ([0260](docs/decisions/0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md)) | Spring lifecycle: start work an event or a `Job`, stop work a `SmartLifecycle` · `post-construct-hooks` |
| `notify/` | something a human must be told | built — a point is routed to channels by `jagt.yml` (`Routes`, `Messages`, `ChannelPosts`, `PointWatch`); the contract is `port/channel/Notification` + `port/channel/ChannelDriver` | twelve-factor IV, a channel a backing service chosen in `jagt.yml` · `RoutesTest` |
| `surface/` | who is asking | built — `board`, `mcp`, `agent`, `ui` | OWASP ASVS 5 level 2 · `NotThePageTest`, `LoopbackOrRootTokenTest`; the board's UX: Nielsen's ten heuristics and WCAG 2.2 AA, its journeys and principles [`ux`](docs/rules/design/ux.md), scored by the `ux-review` skill ([0320](docs/decisions/0320-ux-is-a-sphere-with-nielsens-heuristics-and-wcag-as-its-floor.md)); the board's `ui/`: `boardTest` (V8 coverage per file, `board/coverage-floors/floors.json`, a branch floor of a file whose count moves with async timing: the lowest seen minus 3 points, rounded down), `node --test` under c8 |
| `command/` | what a human asks that no task owns | built — `GlobalCommand` + `GlobalCommands`, one class per verb | command pattern, one class per verb · `KindsTest` |
| `protocol/` | what crosses into jagt, and what makes it valid | built — every tool, every read, the hooks | ASVS V2 input validation against a JSON Schema · `SchemaTest`; the board's `core/grammar`: `node --test` under c8 |
| check | a rule the code must keep, held for every source set of every project | built — `build-logic`'s conventions apply Checkstyle, Error Prone and NullAway to every source set; `checkScope` fails a source set with sources that lacks one; a rule test reads `SourceRoots`; main-only only for who in production may act and what a test names as its fixture ([0162](docs/decisions/0162-a-check-holds-for-all-code.md)) | ISO/IEC 25010 maintainability · Checkstyle, Error Prone, NullAway, `cognitive-complexity`, `duplication`; the board's JS, `cd board`: `npm run lint` (Prettier, ESLint, tsc strict, jscpd at 75 tokens), `npm test` (c8), `npm run mutate` (Stryker), in CI's `test` job |
| fitness function | one automated fitness function with a measured number, a threshold and a direction, in one place in the reserved tree | built — `fitness.yml` read by the included build `fitness/`; a coded fitness function a `Fitness` class found by id ([0209](docs/decisions/0209-one-fitness-yml-declares-every-fitness-function-in-a-reserved-tree.md)); its own boundary [0210](docs/decisions/0210-fitness-is-an-included-build-with-its-own-boundary.md) | Building Evolutionary Architectures, ch. 2; ISO/IEC 25010 and 25012 section names · `FitnessTest` |
| `startup/` | why the assembly must not start | built — `port/host/StartupCheck`, `StartupValidation` and every check | fail-fast configuration validation · `StartupValidationTest` |
| deployment example | a file a user copies and edits to run jagt somewhere, in `examples/`; `.dist` stays for a file whose copy is ignored | built — `Dockerfile` and `docker-compose.yml` (jagt's own image), `examples/agent-image.Dockerfile`, `examples/kubernetes.yml`, `examples/server.env`; one walk-through, [`docs/server.md`](docs/server.md), [0171](docs/decisions/0171-the-image-is-a-base-without-agent-clis.md) | twelve-factor app, Kubernetes restricted Pod Security Standard · `KubernetesManifestsTest` |
| `roles/<id>/` | an optional role, off or absent with jagt still whole: nothing outside its modules names or needs it (owner 2026-11-19): a role's words stay in its modules, core holds only the pinned kinds (`RoleModules`); its `design.md` (use cases as WHEN/THEN, who triggers it, its cost against a session doing the same), agreed before its first code, then its definition (`points` the role raises), brief, cases and eval, composed into the task chart; a third shape is a job with no region, the code reviewer ([0231](docs/decisions/0231-a-code-reviewer-role-posts-notes-on-requests.md)) | built — `role.yml` → `RoleDefinition` and `CheckerRegion` (its words: [`docs/role-vocabulary.md`](docs/role-vocabulary.md)), the Master's `MasterRegion`; its classes sit in the package set `RoleModules` declares, `RoleNamesFitness` | use cases as WHEN/THEN before code · `RoleNamesFitness` |
| script | a program the repository stores to run from a shell or a CI step | built — **logic is Java**: a `build-logic` task (`testsFor`) or a JUnit suite in its own source set (`installTest`), under the build's floor (Checkstyle, complexity, duplication, JUnit, pitest). **Shell only** where no JVM runs yet (`install.sh`, `install.ps1`, the container `entrypoint.sh`), where a JVM is wrong (a fake CLI a suite spawns; an example project a suite hands jagt to work on, `stand`'s `realwork/`, Python too), or as a one-call wrapper of a tool (scans, publish, the container and Linux suites); `mcp_client.js` stays a per-session Node bridge, one JVM per session being the cost. **Speed decides the edge**: a script stays shell when Java's start breaks its latency budget for how often it runs; measured 2026-11-22 on a laptop, a JVM starts in 0.05 s, a warm Gradle task in 0.7 s, a cold one in 7 s. **Done**: Java — its tests and `fitness` green; shell — one bats case per promise and a run on a real setup | Google Shell Style Guide, "When to use Shell": past 100 lines or with non-straightforward control flow, a structured language · `scripts-are-java` ([0227](docs/decisions/0227-a-script-with-logic-is-java.md)); where a script runs, by tier: [`ci`](docs/rules/ci.md) |
| contributor guard | a hook script that refuses one mistake of a contributor's agent session, shared by every contributor | built — `scripts/guards/*.sh` launch the module `guard` (`lib/run.sh`): the bare command on stdin, exit 2 blocks, any other exit allows; wired by a `jq` pipe in the tracked `.claude/settings.json`; `orchestrator-backend/scripts/ci-local.sh` records the green tree `push-after-local-ci.sh` reads; the loop, the backlog and the owner's limits stay private ([0230](docs/decisions/0230-contributor-guards-are-tracked-shell-the-loop-the-backlog-and-the-owners-limits-stay-private.md), [0362](docs/decisions/0362-a-guard-script-is-a-launcher-and-java-reads-the-command.md)) | Google Shell Style Guide, "When to use Shell": a script launches, Java reads the command; one guard call 0.12 s, measured 2026-12-25 · `guardsTest`: shellcheck, bats per promise; `:guard:test` |

**A new kind names its sphere's standard and the check pinning it before its first code.** The gates of testing, QA,
operations and supply chain have one inventory, `openspec/specs/engineering/spec.md`; [`docs/practices.md`](docs/practices.md) copies them.

`service/` is the rest: work kinds share — git, the state file, config, worktrees, agent sessions — because a class two kinds use belongs to neither;
the Master's reading is `service/master/`. So does a rule one surface asks (`OwnStatusReports`, `HandBackDue`): a surface never decides. `KindsTest`
asserts it. `FitnessTest` ratchets each kind's count to `fitness.yml` ([0176](docs/decisions/0176-every-kind-has-a-ceiling.md)). The board renders
`flow/view/TaskView`; a report is text from the `GlobalCommand` that owns it.

## Who decides

**The machine decides, a model only judges** ([0006](docs/decisions/0006-the-machine-owns-every-move-a-model-only-judges.md)):
legality, a trigger, a gate and a retry are the orchestrator's, deterministic; only a read's verdict is a model's.
A model never decides legality; the machine never judges; no role asks what the machine allows or does another role's part.

| act | the orchestrator decides | a model may only | enforced by · decision |
|-----|--------------------------|------------------|------------------------|
| a status | the chart over stored facts, by two doors | report an outcome; a status the table or facts refuse is held | `ReportLandings.reportable`, `FlowEngine`, `Reconciliations.reconcile`, `FlowDoorsFitness` · 0006, 0268 |
| a move | what the chart allows, offered as `Move.actions()` | press an offered one; the Master holds a Master case | `FlowRules.allows`, `MoveClasses`, `CaseDoor` · 0006, 0264, 0214 |
| a guard | the line of a tool call or a push, never its intent | nothing: its line is refused, never argued | `ToolGate`, `ReadGate`, `WorktreeHooks` · 0004, 0027, 0044 |
| a retry | each job's own policy today, one `Reconciler` run by `job/reconcile/ReconcileJob` (0260): wait, re-run, restart, a named stop | nothing; a loop stops the task | `InfraRerunEffect`, `LoopBreaker`, `ReconcileJob` · 0105, 0133, 0260 |
| a push | one task branch per session, by a ship instruction; a shared branch only by deploy or revert | push its own branch when told | `ToolGate`, `WorktreeHooks`, `DeployRunner` · 0005, 0044 |
| a deploy | the saga record, one runner; `deploy.onApproval` | the Master presses it only if `mine` leaves `deploy` out | `DeployRunner`, `CaseDoor`, `MasterCheck` · 0112, 0201, 0214 |
| a plan approval | the human, or the Master when `mine` leaves `plan` out | judge the plan; the first and a later plan are two rights | `Turns.next`, `MasterRight.PLAN`/`REPLAN` · 0064, 0214, 0245 |
| a review verdict | the typed verdict, stored with its hand-back, acting only at its turn | judge the round and write the verdict; a file jagt did not write counts for none | `MasterReview`, `MasterReviewJob`, `Turns` · 0077, 0081, 0089, 0095 |
| a check's verdict | when a check opens, which outcomes end it, the status from its facts | answer rows in the role's schema | `CheckerRegion`, `RoleDefinition.Replies`, `CheckerCheckJob` · 0116, 0149 |
| a note on a request | one read per new head; a post only on a request no task holds | draft findings, one answer per bot note | `CodeReviewJob`, `RoleModules.CHECKERS` · 0231, 0240 |
| a question to the human | whose turn: the Master if `mine` leaves `answer` out, else the human | report `outcome=question` before asking | `AgentReport.QUESTION`, `Turns.next` · 0153, 0214 |

| role | judges only | never | enforced by · decision |
|------|-------------|-------|------------------------|
| task session | its own work and its status report | decide a status; verdict its round; push, post or lift a stop unasked | `ReportLandings.reportable`, `ToolGate`, `WorktreeHooks` · 0001, 0006, 0044 |
| Master (the arbiter) | a round and a plan; in `act`, the presses `mine` leaves | write code; take a permission, `do`, `resume` or `act`; invent a move | `Arbiter.Profile`, `MasterRight`, `CaseDoor`, `ReadGate` · 0010, 0043, 0153, 0214 |
| acceptance | a deployed change against its ticket, row by row | fix code, deploy, plan or lift a stop | `CheckerRegion`, `RoleDefinition` `replies`/`tools`/`points` · 0116, 0155, 0203 |
| triage | a stop: who, class, family, safe or not | lift, press, send or write | `StopTriageJob`, `ReadGate` · 0149 |
| code reviewer | a request's diff, as findings and notes | move a task, approve, merge, push | `CodeReviewJob`, `RoleModules.CHECKERS` · 0231, 0240 |
| assistant | one text into one command, or a tool-less read | run what the gate refuses; hold a conversation's turn | `HeadlessClaude`, `NaturalLanguageDispatch` · 0006, 0027, 0072, 0135 |

## The rings

Arrows point **inward only**: `adapter/` — the only place an OS is named, and where every vendor lives — implements the ports, and the use cases
(`capability/` `command/` `job/` `notify/` `service/` `surface/`) use the centre, `port/` `task/` `flow/` `protocol/`: the records, the rules, and the
interfaces they declare. `port/` is *inside* that centre: the rules write those interfaces for their own needs, and `flow/` depends on them.

`RingsFitness` asserts exactly this, on the bytecode through ArchUnit, on the text where bytecode is blind:

- `task/`, `flow/` and `port/` depend on no other ring; `protocol/` only on them; `task/` on neither `flow/` nor `port/`, and `port/` not on `flow/`.
- no two top-level folders depend on each other; none between centre and edge on `adapter/`; none holds a static mutable field (`static-state`).
- those four import no Spring; Lombok per [0107](docs/decisions/0107-one-lombok-set-core-included.md); Jackson annotations stay (file format).
- no OS name (`osascript`, `notify-send`, `setsid`, an install prefix, a Windows shell), vendor or editor name in a source outside `adapter/`.
- it proves it read every ring, so no refactor empties it; blind to resources, scripts and a host's words; exempts only `RenamedKeys` (retired keys).

## The flow machine

**No capability writes a status.** It reports an outcome; the table maps it to one. Each `flow/` type, one question:

| type | answers |
|------|---------|
| `flow/capability/TaskCapability` | `Outcome run(taskId)` — and names no `TaskStatus` |
| `Outcome` | OK, NOTHING, RELAYED, CONFLICT, PARTIAL, GONE + the sentence, the stamp, the cause |
| `TaskChart` | the regions and their edges: `edge(chart, DEPLOY_CONFLICT, "conflicted repository left", move, DEPLOYED)` — one per status move |
| `ConflictEnding` | which reads end a deploy conflict, by its cause, and under which stops; `job/conflict/DeployConflictJob` walks it |
| `TaskOffers` | which statuses offer which action: a self-loop per action, guarded by the task's facts |
| `FlowRules` | the questions asked of the chart — `allows`, `allowed`, `next`, `targets` — and no declaration |
| `Facts` | the guard's second argument — an open request, a live deploy, and a liveness probe passed as a SUPPLIER |
| `FlowEngine` | door one: `rules.allows?` → `capability.run` → `rules.next(outcome)` → ONE status write |
| `FlowReports` | door two: a task's report (`ReportRules`, `ReportLandings.reportable`), the host's reads (`DeployReports`) and the tick landing them (`Reconciliations`) ([0260](docs/decisions/0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md)) |
| `Generation` | the counter a read was taken at; a landing on a state that moved past it is dropped ([0261](docs/decisions/0261-a-read-carries-its-generation-and-every-fault-meets-every-step.md)) |
| `task/observe/Observation` | a fact read from outside, typed, naming its coverage and its unread variant with a cause; text never becomes one unparsed ([0291](docs/decisions/0291-every-fact-the-chart-reads-is-a-typed-observation.md)) |
| `Reconciler` | `decide(task, now)`: STAY, LAND, RERUN, RETRY, RESTART or STOP from stored facts alone (0260); model-checked; `job/reconcile/ReconcileJob` is its production caller |
| `ProgressStep` | a piece of work in flight jagt waits on, one of six, derived from the stored facts, never stored |
| `StepPolicy` | one step's row: the retries and restarts a missed beat earns, the red reads, then its named stop |
| `Beat` | a step's last sign: since, last at, attempts, red reads |
| `MoveClasses` | the regions each kind of move concerns, and its class in every state no edge takes it in ([0264](docs/decisions/0264-a-move-has-a-declared-class-in-every-state.md)) |
| `TaskAction` | a verb, named once for every surface |
| `Capabilities` | every `flow/capability/TaskCapability` there is, one per action — the `capability/` kind's registry |
| `Phase` | the step of a task's life a human reads |
| `Pipeline` | what the host last said about the checks, as a verdict rather than as its own wording |
| `task/turn/AgentReport` | what the task's last report means — a question, a permission, no changes, or plain; never parsed from its line |
| `RoundState` | what the last round left behind: that report, plus whether drafted replies are waiting |
| `DashboardLine` | the one contextual line under a card, empty whenever status and next move already answer |
| `Refusal` | a refusal a caller must act on rather than only show |
| `Turns` | who holds a task's turn, from its status, its report and the Master's profile; `Owner` names whose |
| `task/turn/Turn` | that turn on the task: holder, the step that opened it, its digest, since when, each step's last mark |
| `Move` | what can be done to this task, whose turn it is, how loudly it asks; `Attention` is that loudness: one value for the badge, the count and the filter |
| `TaskView` | what the board renders, built by `service/task/TaskViews` |

- The lifecycle's legal moves are `flow/TaskChart`, each region drawn as the `flow/` row of [the kinds](#the-kinds) names.
- What was told once is the ledger `task/turn/ToldOnce`, written by the reducer alone
  ([0144](docs/decisions/0144-what-was-told-once-is-one-ledger-written-by-the-reducer.md)); the other marks are bookkeeping, written by `withMark`.
- `withStatus` has exactly two callers outside the record: the two doors (`FlowDoorsFitness`). A task is born at NEW (`service/TaskProvisioning`).
- **A move with no edge in `TaskChart` is not in the table**; `FlowRules.allows(...)` is what engine and projection query.
- **An outcome with no stamp keeps the line the task already carries**, and still transitions if the table names one.
  PARTIAL alone refuses: stamped first, thrown second, so half a change on a shared branch is recorded.
- **An interceptor** (`flow/capability/CapabilityInterceptor`) wraps a verb and may refuse, stopping the work *and* the transition.
- **`Facts.projected`** assumes no live agent, at no cost; the gate runs the real probe, so a stuck SHIPPING card offers SHIP and may be refused.

## The artifact chain
A lifecycle is read as artifacts, not phases: every step ends by writing something the next one reads; the chain is the audit trail.
The framing is [the AI-native SDLC playbook](https://claude.com/blog/the-ai-native-sdlc-playbook)'s; jagt is its loop from accepted plan to deploy.

| step | what it leaves behind | where |
|------|----------------------|-------|
| `do` | the task as the agent read it, and the rules it works under | `AGENTS.md` in the worktree (`service/worktree/briefing/SubAgentBriefing`) |
| a ticket's stint read | the ticket as read once per working stint, kept while its fingerprint holds | `ticket-texts/`, beside `state.json` (`service/assistant/TicketTexts`) |
| a plan | what the agent will do, and the probes jagt runs | `plan.md`, at PLAN_PENDING |
| a relay | the one instruction standing right now, and no older one | `task_context.md` |
| the agent works | the diff | the task branch |
| `ship` | the change folded into the specs, commits, a pushed branch, a request per repository | the branch, `reviewRequests` |
| a round | what the agent means to answer, before anything is posted | `review_replies.md` |
| any report | the sentence, its stamp, whose move it is | `state.json` |
| `deploy` | the merge commit `revert` walks back | the deploy branch, and the task's `deployment` |
| `done` | the documents and `finished.json`, copied out before the worktree goes | `archive/<yyMMdd-HHmmss>-<taskId>/`, beside `state.json` |

- **Only the middle is in git**: branch, commits and request outlive the task; the documents are copied out
  first (`capability/done/FinishedArtifacts`) and never read back, so changing their format migrates nothing.
- **The chain is readable while the task lives** — `code <alias>` opens the worktree holding all of it.
- **The front of the chain can be your own words**: with no ticket, what you typed is the task, names its branch, and lands in `task_context.md`.

## Ports and who answers them

| port | implemented by |
|------|----------------|
| `TaskStore` | `service/StateService` |
| `AgentPresence` | `service/presence/SessionPresence` |
| `flow/capability/{TaskCapability,CapabilityInterceptor}` | one `TaskCapability` per verb under `capability/`; interceptors `capability/ship/SpecFold`, `capability/stop/DeployLiftsStop`, an install may add its own step |
| `Specs` | `adapter/worktree/OpenSpec` |
| `AgentRuntime`, `AgentFiles`, `AgentLaunch`, `AgentProvisioning`, `AgentScreen`, `AgentTranscript`, `AgentWords` | `adapter/agent/claude/ClaudeAgentRuntime`, `adapter/agent/StubAgentRuntime`, `adapter/agent/{codex/Codex,opencode/OpenCode}AgentRuntime`, `adapter/replay/ReplayAgentRuntime` — the CLI's own files, how a session starts and re-enters, a worktree's setup and removal, what a window shows, what a session record holds, its own answers |
| `{Tracker,Routing,CodeHost,Command}Assistant`, `McpHealth` | `adapter/assistant/HeadlessClaude<port>`, `reach/ClaudeMcpHealthProbe`; `Replay<port>` for tracker and code host |
| `RequiredMcpServers` | `service/assistant/SeamMcpServers`: the servers the tracker and code host seams name, no list of its own ([0318](docs/decisions/0318-an-mcp-server-is-named-on-its-seam.md)) |
| `CodeHost`, `HostPipelines`, `RequestNotes`, `CodeHostCommands` | `adapter/codehost/ChosenCodeHost` choosing a `CodeHostDriver` (`GitHubCli`, `GitLabCli`, `CommandPipeline`, `NoCodeHost`, `ReplayCodeHost`) by `codeHost`, `adapter/codehost/notes/ChosenRequestNotes` a `NotesDriver` the same way; re-running a pipeline, closing a request and opening the acceptance workspace's request are jagt's code-host writes; `CodeHostCommands`: `adapter/codehost/cli/{github/GitHub,gitlab/GitLab}Commands` — each code-host CLI's word, read verbs and command groups, every one judged by `service/gate/ToolGate` wherever it stands |
| `RoundReviewer`, `CheckerReader` | `adapter/assistant/Chosen<port>` choosing a driver by config (`HeadlessClaude<port>`, OpenCode), `Replay<port>` (a stand recording played back) |
| `EnvironmentProbe`, `DiagramCheck` | `adapter/assistant/HttpEnvironmentProbe`; `adapter/diagram/MermaidDiagramCheck` — a picture checked by Mermaid's own parser |
| `FlowRunner`, `TrackerWorkflow` | `adapter/flows/FlowsRunner` choosing `PlaywrightRunner` by `flows.driver` in the role folder, read per run — scripted flows run as argv, judged from the JSON report; `adapter/tracker/{JiraWorkflow,NoTrackerWorkflow}` |
| `Reach` | `service/reach/ReachLedger` — jagt's lost reach per driver and host, held in memory, written by the drivers, read by the board's head and `login`; `adapter/assistant/AssistantBreaker` writes the assistant's outage into it |
| `ChannelDriver` | `adapter/channel/{DesktopNotifier,CommandChannel,TeamsWorkflowChannel}` — one per channel `kind`; `notify/Notifications` routes a point to the channels `jagt.yml` lists |
| `Processes`, `HostMachine` | `adapter/ProcessRunner`; `adapter/host/SystemHost` — OS name, home, temp and working directory, environment, executables on PATH, the running jar; `Processes.process` reads a process by id through `adapter/host/RunningProcesses`; `adapter/host/StartEnvironment` builds every child process ([0353](docs/decisions/0353-a-child-process-environment-and-a-host-read-have-one-holder.md)) |
| `TaskWindows`, `CommandWindows`, `WindowScreen`, `WindowInput` | `adapter/{tmux/Tmux<Role>,herdr/host/Herdr<Role>}` by `session-host`, one class per role ([0281](docs/decisions/0281-a-port-is-split-into-roles-a-driver-composes.md)); `openCommandWindow` runs a command as a window's process |
| `WindowStream`, `ReadScope` | `adapter/{tmux/TmuxWindowStream,herdr/HerdrWindowStream}` by `multiplexer`; `adapter/{tmux/TmuxReads,herdr/HerdrReads}` — a job run lists the windows and processes once for every task it visits ([0147](docs/decisions/0147-the-tick-scope-is-its-own-port.md)) |
| `SessionLog`, `SubscriptionUsage` | `adapter/agent/log/ClaudeSessionLog` — what a session's own log says it last did; `adapter/agent/{Claude,Codex}SubscriptionUsage` |
| `BuildTools`, `LineDiff`, `RequestlessShip`, `ToolGateEnvelope`, `WorktreeProcesses`, `WorktreeContainers` | `adapter/worktree/{RepositoryBuildTools,DiffUtilsLineDiff,LsofWorktreeProcesses}`, `service/repo/HostlessShips`, `adapter/agent/hook/ClaudeToolGateEnvelope`; `WorktreeContainers`: `adapter/worktree/{compose/DockerComposeContainers,NoWorktreeContainers}` by `orchestrator.containers` |
| `UserNotifier`, `KeepAwake` | `adapter/macos/MacNotifier`, `adapter/linux/LibNotifyNotifier`, `adapter/channel/NoNotifier`; `adapter/macos/Caffeinate`, `adapter/linux/SystemdInhibit`, on another OS no `KeepAwake` bean |
| `TerminalDriver`, `EditorDriver` | `adapter/terminal/AbstractKittyTerminalDriver` (+ one per platform), `NoTerminalDriver`, `{CliEditorDriver,NoEditorDriver}` |
| `CurrentPointer`, `ReleaseFeed`, `Supervisor`, `ExitAfterAnswer` | `adapter/release/{InstalledCurrentPointer,GithubReleaseFeed,NoReleaseFeed}`, `adapter/{macos/LaunchdSupervisor,NoSupervisor,ProcessExit}` |
| `Telemetry` | `adapter/telemetry/{NoTelemetry,OtlpTelemetry}` by `telemetry.kind` — events built by `job/telemetry/TelemetryRelay` ([0331](docs/decisions/0331-telemetry-is-an-allow-listed-seam.md)) |
| `GitDistrust`, `JobFaults`, `ShipReadiness`, `ScenarioReach`, `ShellEscapeReach`, `NotificationSink`, `StateEvents` | `service/git/TrustedGitState`, `job/scheduler/JobFaultBook`, `job/codereview/request/LedgerShipReadiness`, `service/reach/{ScenarioReadiness,AgentShellEscape}`, `notify/Notifications` — ports only the use cases answer; `StateEvents`, a `RuntimeWiring` bean, publishes a Spring event |
| `flow/source/{CurrentOrigin,MergedRefresh}` | `service/ThreadOrigin`, `service/repo/MergedRequests` — reads the chart takes from the use cases, no OS or vendor behind them, so no ports |
| `StartupCheck` | `startup/` and the edge — see [Assembly validation](#assembly-validation) |
| `AgentWorktree`, `McpVerdict`, `Notification`, `Delivery`, `Answer`, `Sandbox` | nothing: value **records** the ports pass |

- **Every third party jagt talks to is a row here**, its driver chosen by a `jagt.yml` key with a default; a vendor guessed
  from a name, a URL or a host is a defect ([0130](docs/decisions/0130-every-third-party-is-a-configured-seam.md)).
- **A driver that cannot reach its party fails jagt, not a task**: the board's head carries it, never a card's stop.

## The package map
Every package of every module, one line each, in [`docs/architecture/package-map.md`](docs/architecture/package-map.md);
`PackagesTest` fails on a package or a row missing, or one over its limit. A new package gets its row there.

## Where a new thing goes

| you want to | do this |
|-------------|---------|
| add a per-task verb | a constant in `flow/capability/TaskAction`, a class in `capability/`, **and** its offer in `flow/TaskOffers` with the edge in `flow/TaskChart` leading each outcome |
| add a report | one `GlobalCommand` in `command/` with `report()` true — the board picks it up |
| add a launch shortcut | a `GlobalCommand` whose `part()` names the board form it opens |
| replace a built-in verb | another `TaskCapability` for the same action with a higher `priority()` |
| run something before/after a verb | a `flow/capability/CapabilityInterceptor` for that action — never a new status |
| add unattended work | one `BackgroundJob`; `JobScheduler` schedules it and the `jobs` report lists it |
| notify somewhere else | one `ChannelDriver` in `adapter/` and a channel of its `kind` in `jagt.yml`; no caller changes |
| support another host, tracker, agent or OS | one adapter behind its port, plus the `@ConditionalOnProperty` value |

- A verb reaches the board from `TaskAction`: `Move.actions()` is legal only, `FlowEngine` refuses the rest, `startup/FlowCheck` one nobody offers.
- **The tree shows layers, then features, then kinds**: a new kind is named in
  [the package map](docs/architecture/package-map.md) before its first class;
  three classes of one kind get a sub-package; no package holds one class or more than ten ([0166](docs/decisions/0166-packages-are-architecture.md)).
- `do` and `resume` are named literally only in tier 2: `PaletteContext`'s prompt maps a line onto them, `NaturalLanguageDispatch` runs them.

## The board is two rings too
The board is an app of its own in `board/`, in three layers behind one contract: [`docs/board-architecture.md`](docs/board-architecture.md).

## The agent system is a ring
The coding agent is an adapter; the inner rings know one port — launch a session in a worktree, provision it, name its instruction file.
- **How an agent reaches the MCP server is the adapter's business**: direct HTTP with a working-directory header, or a stdio bridge.
- **What a session is doing is read, never asked**: a CLI's log answers liveness (`lastSessionActivity`), its hooks report a stop (`surface/agent`),
  no model in either: a tokenless session still reaches the board. A CLI's reported events are a resource (`adapter/…/resources/hooks/`), not Java.
- **What a session may push is refused below the CLI as well**: `service/git/WorktreeHooks` writes a `pre-push` into the worktree's own `.jagt/hooks`;
  the launch command points its git at it, so every CLI meets it and nothing enters the repository ([`git`](openspec/specs/git/spec.md)).
- **The one-shot assistant is a separate port**, jagt's only spend, so metered: a local model may map text to commands
  while a vendor CLI runs the sessions. **Cloud and local models alike** ([0128](docs/decisions/0128-cloud-and-local-models-alike.md)):
  the model behind a session is the CLI's own setting; a feature built on a cloud trait (cache, limits, spend) works without it.

## Assembly validation
At startup, **one report of everything wrong**, never first-failure, because a half-valid assembly boots and then does nothing:
`port/host/StartupCheck` implementations are collected by `startup/StartupValidation`, which throws `Misconfigured` once with every problem. Some
live in `startup/`, the rest at the edge, which can name the key that fixes it. The composition half, and what of it exists:

| # | check | state |
|---|-------|-------|
| 1 | every flow rule names a registered capability | run time only, and as an `IllegalStateException` — a 500, not a sentence |
| 2 | every status something can put a task into | built (`startup/FlowCheck`); no "stuck status" check beside it: the report door judges the status being reported, not the one being left, so none can trap a task |
| 3 | every (status × capability × outcome) decided | planned — needs a capability to declare its outcomes |
| 4 | a job's declared capability and watched statuses exist | partly — a `TaskJob` declares its `Watch` and `JobScheduler` hands it only those tasks (`JobsTest`); capability still planned |
| 5 | a required port capability present in the selected adapter | weak form: a configured type resolves to a bean, and the platform it was picked for is the one jagt runs on (`adapter/PlatformCheck`); it checks nothing about thread resolution, tab titles or an attachable session host |
| 6 | one owner per id | built for all three registries: it refuses to start on a duplicate or blank job id, a duplicate command verb or an equal capability priority |
| 7 | every role under `roles/<id>/` compiles and composes into the chart | built (`service/role/InstalledRoles`, `startup/role/RoleCheck`) — a role that does not is skipped with its reason, a note and never a problem |

- **The refusing half exists; the degrading half is the roles alone** — a missing kitty refuses rather than falling back.
  A role refused by its lint is left out and the rest start (`StartupCheck.notes`).

## The build
Nine Gradle modules under `orchestrator-backend/`, the compiler holding the dependency rule; `module-isolation` pins a module's inside (0211).

| module | holds | sees |
|--------|-------|------|
| `:statechart` | `dev.jagt.statechart`: a Harel/SCXML statechart engine, a pure macrostep over regions and a data model | the JDK and JSpecify only, no jagt type |
| `:core` | `task/` `flow/` `port/` `protocol/` | nothing of jagt's, no Spring |
| `:usecase` | `capability/` `command/` `job/` `notify/` `service/` `config/` `startup/` | `:core` |
| `:adapter` | `adapter/` | `:core`, `:usecase` |
| `:surface` | `surface/` | `:core`, `:usecase` |
| `:stand` | `stand/`: the Blood Games harness, built apart; nothing consumes it and the jar never ships it | `:core`, `:usecase`, `:adapter` |
| `:mutation-scope` | `dev.jagt.mutationscope`: the pitest filter that keeps `pitestDiff`'s mutants on changed lines, loaded by pitest's tool classpath ([0196](docs/decisions/0196-pitestdiff-mutates-only-the-changed-lines.md)) | pitest only |
| `:guard` | `guard/`: the contributor guards' reader and checks, run by `scripts/guards/lib/run.sh` from `guard/build`, never shipped ([0362](docs/decisions/0362-a-guard-script-is-a-launcher-and-java-reads-the-command.md)) | the JDK only, no jagt type |
| root | `OrchestratorApplication`, `FlowWiring`, `FlowEngineWiring`, `FlowReportWiring`, `RuntimeWiring`, `HttpWiring`, `ExecutorWiring`, `application.yml` | all four — the assembly |

- Tests live with what they test: `:core:test` (no container), `:usecase:test`, `:adapter:test` (real git, `lsof`, binaries; a `:usecase` class
  only a real binary tests honestly goes here), `:surface:test`, `:stand:test` (the stand harness's own), and the root's own few.
- Seven suites stay out of `check`: `e2eTest` (git + tmux, real worktrees), `standTest` (docker, kind), `boardTest` (a real browser),
  `linuxDriverTest` (Linux binaries, container), `promptEval`, `roleEval` and `docsEval` (the assistant's CLI, tokens).
- `spotlessCheck` (google-java-format, every source set) is in `check`; `build-logic/` and `fitness/` are included builds, one plugin per concern.
- **A bean has one constructor**, the one a test calls too: what varies (a clock, a pool, a policy, a host fact) is a collaborator
  `RuntimeWiring` or `adapter/host/SystemHost` supplies (`constructors-called-from-main`).
  `config/` keeps what the human wrote; the edge resolves a binary, so no use case names `adapter/host/Executables`.
