# Features
[← README](../README.md) · Each line names one thing jagt does and links to its requirement; the spec is the truth, this is its index.

## Acceptance probes · [spec](../openspec/specs/acceptance-probes/spec.md)
- **Declared probes** — A plan lists its acceptance checks as typed probes, never as prose.
  [spec](../openspec/specs/acceptance-probes/spec.md#requirement-a-plan-declares-its-probes-in-one-form)
- **Probes and flows** — jagt records what the plan's probes printed; the acceptance read names flows, run on a listed environment as report rows.
  [spec](../openspec/specs/acceptance-probes/spec.md#requirement-jagt-runs-the-probes-at-verifying)
- **Parts** — A plan may split a task into parts, one session each, on one card. [spec](../openspec/specs/acceptance-probes/spec.md)
- **Tagged criteria** — A plan lists the ticket's acceptance criteria, each tagged here, elsewhere or wrong; one without is refused.
  [spec](../openspec/specs/acceptance-probes/spec.md#requirement-a-plan-carries-its-tagged-acceptance-criteria)

## Attention · [spec](../openspec/specs/attention/spec.md)
- **Questions come first** — A session that needs an answer says so before anything else, and the move becomes yours.
  [spec](../openspec/specs/attention/spec.md#requirement-a-question-is-reported-first)
- **Silence is noticed** — A stalled, crashed or waiting session is flagged unasked; a silent one is nudged, restarted once, then stopped.
  [spec](../openspec/specs/attention/spec.md#requirement-silence-is-read-by-the-watchdog-and-recorded-by-the-reducer)
- **Attention tiers** — What needs you is ranked, counted in the header and filterable by whose move it is.
  [spec](../openspec/specs/attention/spec.md#requirement-every-status-names-its-attention-tier)
- **Badge names the act** — Each badge says which action waits for you, with a sentence in its tooltip. [spec](../openspec/specs/attention/spec.md)
- **Notifications routed per point** — `notifications.channels`/`.points` route each point of a task's life to a channel, once, with your own text.
  [spec](../openspec/specs/notification-routing/spec.md#requirement-a-point-is-routed-to-the-channels-jagtyml-lists-told-once-per-key)
- **Teams channel** — A `teams` channel posts a point as an Adaptive Card to a Workflows webhook, its links as buttons.
  [spec](../openspec/specs/notification-routing/spec.md#requirement-a-teams-channel-posts-an-adaptive-card-to-a-workflows-webhook)

## Board · [spec](../openspec/specs/board/spec.md) · [oidc login](../openspec/specs/oidc-login/spec.md)
- **One surface** — Cards, gates share rules. [spec](../openspec/specs/board/spec.md#requirement-the-board-is-the-one-surface-over-one-projection)
- **Judge on the board** — A failed check's output, what Trust adopts, `tail` and `worktrees`. [spec](../openspec/specs/board-judgement/spec.md)
- **Command palette** — Type a command, or free text that a model turns into one proposed command.
  [spec](../openspec/specs/board-verbs/spec.md#requirement-tier-1-is-grammar-tier-2-only-proposes)
- **Lost reach on the head** — A lost reach (code host, MCP server) is one head mark, no card's stop; login on the Session tab, OAuth by pasted URL.
  [spec](../openspec/specs/board/spec.md#requirement-a-lost-reach-shows-in-the-boards-head)
- **Cut-short starts** — A restart keeps one on the head till `resume <key>` or `resume <key> discard`. [spec](../openspec/specs/task-start/spec.md)
- **A base per ticket label** — `baseByMarker` cuts a task from the base its label maps to. [spec](../openspec/specs/task-start/spec.md)
- **Settings dialog on the gear** — Theme, language, `jagt.yml` in sections. [spec](../openspec/specs/board-settings/spec.md)
- **Board as its own app** — `board/` from the jar or `orchestrator.board.dir`; coupled by `contracts/`. [spec](../openspec/specs/board-app/spec.md)
- **A plan folded to what you judge** — `plan.md` opens with the idea, the defect, the criteria and the open decisions; each implementation
  section is collapsed in the Artifacts tab, its summary marked when a line inside changed since your approval.
  [spec](../openspec/specs/board-diff/spec.md#requirement-a-plan-opens-with-what-the-human-judges-and-folds-the-rest)
- **Accessible board** — axe-core checks every view. [spec](../openspec/specs/board-app/spec.md#requirement-the-board-passes-an-accessibility-check)
- **Board access** — Loopback, `password` or `oidc`; refuses foreign writes; own-origin CSP, login back-off, audit line, owner-only metrics.
  [spec](../openspec/specs/board/spec.md) [spec](../openspec/specs/board-security/spec.md)

## Board workspace · [spec](../openspec/specs/board-workspace/spec.md)
- **One row per task, the open one beside the list** — A row shows status, age and checks; pick one and its detail opens beside the list.
  [row](../openspec/specs/board-workspace/spec.md#requirement-a-task-is-one-row) ·
  [open](../openspec/specs/board-workspace/spec.md#requirement-one-task-is-open-beside-the-list)
- **The open task's tabs** — Session, Artifacts, Code and Diff, and the shell line the Session tab runs: [their own page](features/board.md).
- **Add a project, change a setting, run a job** — Projects and the basic `jagt.yml` settings from the gear; any job runs now.
  [settings](../openspec/specs/project-setup/spec.md) · [run](../openspec/specs/board-workspace/spec.md#requirement-every-job-can-run-now)
- **Project by url** — A `url` with no `path` is cloned; a failed clone marks the head. `localFiles` feeds `copyGlobs`, `refresh` again.
  [url](../openspec/specs/project-setup/spec.md#requirement-a-project-named-by-url-is-cloned) · [refresh](../openspec/specs/task-start/spec.md)
- **Project hover in the new-task form** — Hovering a project shows its `jagt.yml` entry and remote; Start with no project needs `plan first`.
  [spec](../openspec/specs/board/spec.md#requirement-a-mark-says-what-it-replaces)
- **Keys for verbs, who asked** — Every verb shows its key, even one that asks first; each history step names who asked.
  [keys](../openspec/specs/board-workspace/spec.md#requirement-a-verb-carries-its-key) ·
  [who](../openspec/specs/board-workspace/spec.md#requirement-the-history-names-who-asked)

## Cases · [spec](../openspec/specs/cases/spec.md) · [debug reads](../openspec/specs/debug-reads/spec.md)
- **Your own cases** — A case sends a step and opens a turn, or lets the Master move. [spec](../openspec/specs/cases/spec.md)
- **Debug reads** — A CLI reads the log, stops, a transcript, a screen, the Master's feed, threads over `/mcp` or `/api/debug`, changing nothing.
  [spec](../openspec/specs/debug-reads/spec.md#requirement-a-running-jagt-is-read-never-changed-through-its-own-door)

## Git · [spec](../openspec/specs/git/spec.md)
- **Deploy and revert** — Only these two write a shared branch; a revert picks from listed merges, `hand-off` gives the session a git case.
  [spec](../openspec/specs/board-verbs/spec.md#requirement-a-git-case-the-session-can-work-has-a-verb)
  [spec](../openspec/specs/revert/spec.md#requirement-revert-takes-out-the-last-deploy-or-refuses)
- **Ship** — The session commits, pushes and opens or updates its request on the reported base; no code host, push alone. `ship.by: jagt` lets jagt.
  [spec](../openspec/specs/git/spec.md#requirement-ship-hands-the-work-to-the-agent)
- **A repository kept on this machine** — `remote: none` cuts worktrees from the local base, pushes nothing and deploys into the local branch.
  [spec](../openspec/specs/task-start/spec.md#requirement-a-project-names-the-remote-its-branches-are-shared-through)
- **Several repositories** — One task spans several repositories, a worktree in each; `add-repo` attaches one, `remove-repo` drops one.
  [spec](../openspec/specs/repo-attach/spec.md#requirement-a-running-task-gains-a-repository)
- **Trust before credentials** — Git runs with your credentials only under config and hooks you trusted; only you adopt a change.
  [spec](../openspec/specs/git-trust/spec.md)
- **Guards** — A session writes only in its worktrees and tool caches, pushes only its own branch, no force or skipped hooks.
  [spec](../openspec/specs/guards/spec.md#requirement-a-session-writes-only-inside-its-task)
  [spec](../openspec/specs/guards/spec.md#requirement-a-refusal-is-counted-on-its-task)
  [spec](../openspec/specs/git/spec.md#requirement-push-guard-lives-in-the-worktree)
- **Kept session logs** — `archive.retentionDays` keeps each finished task's session logs in its snapshot for that many days, past the byte bound.
  [spec](../openspec/specs/archives/spec.md#requirement-a-done-keeps-the-session-logs-for-the-retention)

## Judgement resilience · [spec](../openspec/specs/judgement-resilience/spec.md)
- **Majority of runs** — An eval case passes when most of its runs do; `-PevalRuns` and `-PevalPasses` set the quorum.
  [spec](../openspec/specs/judgement-resilience/spec.md#requirement-an-eval-case-passes-on-a-majority-of-runs)
- **What jagt heard** — `roleEval` asserts the read gate heard a call in the round's worktree; a Master pattern is one yes-or-no fact.
  [spec](../openspec/specs/judgement-resilience/spec.md#requirement-an-eval-asserts-what-jagt-heard-not-only-what-the-model-said)
  [spec](../openspec/specs/judgement-resilience/spec.md#requirement-a-pattern-the-master-stops-on-is-one-yes-or-no-fact)

## Master · [spec](../openspec/specs/master/spec.md)
- **Master review** — A headless reader judges every handed-back round and writes its verdict for you.
  [spec](../openspec/specs/master/spec.md#requirement-the-master-is-a-headless-run-per-role-not-a-window)
- **Master brief** — The Master judges by a brief you copy, edit. [spec](../openspec/specs/master/spec.md#requirement-the-master-judges-by-a-brief)
- **Master acts for you** — The Master ships and answers; plan and deploy stay yours. Key: `orchestrator.roles.master.mode`, `act` by default.
  [spec](../openspec/specs/master/spec.md#requirement-in-act-the-master-moves-for-you)
- **Rights handed per task** — `hand <task> <right>` gives the Master one plan-gate right for that task alone; its hover lists who holds which.
  [spec](../openspec/specs/master/spec.md#requirement-the-human-keeps-what-mine-and-humanpaths-name)
- **Plan and brief versions** — A plan lists its files; a done task names its briefs; the head flags an edit. [spec](../openspec/specs/refine/spec.md)
- **Protected paths** — A session never edits a path in `projects.<p>.protectedPaths` (empty by default); a hand-back changing one stops the task.
  [spec](../openspec/specs/guards/spec.md#requirement-a-projects-protected-paths-are-refused-to-its-sessions)

## Platform · [spec](../openspec/specs/platform/spec.md) · [supervisor](../openspec/specs/supervisor/spec.md)
- **Keep awake** — The machine stays awake while the Master acts, polls run or tasks are being taken. Key: `orchestrator.keepAwake`, off by default.
  [spec](../openspec/specs/platform/spec.md#requirement-the-machine-stays-awake-only-when-asked)
- **English and UTC** — Every time on the board and in a report is UTC and every text English, whatever the machine's or browser's locale.
  [spec](../openspec/specs/platform/spec.md#requirement-jagt-shows-every-time-in-utc-and-every-text-in-english)

## Protocol · [spec](../openspec/specs/protocol/spec.md)
- **Reports validated once** — A session's report is checked at the door and every violation comes back together, typed.
  [spec](../openspec/specs/protocol/spec.md#requirement-validation-reports-every-violation-at-once)
- **Tickets through your MCP** — Tracker and code host are read through your own MCP servers; jagt holds no token.
  [spec](../openspec/specs/protocol/spec.md#requirement-a-ticket-is-read-through-the-humans-mcp-servers)
- **Tracker intake and close** — Ready tickets open tasks, done ones close them, Markdown files too; `tracker.mode`, off by default.
  `tracker.intake.maxYours` caps it on your reviews. [spec](../openspec/specs/unattended-work/spec.md#requirement-three-jobs-read-the-tracker)
- **Take screen** — `tracker.screen` refuses at take a ticket matching a pattern or carrying a disallowed attachment type; empty by default.
  [spec](../openspec/specs/protocol/spec.md#requirement-tracker-stages-open-and-close-tasks)
- **Says why** — A session's report and a new task each give one sentence why, read in the step's hover. [spec](../openspec/specs/protocol/spec.md)
- **Required checks** — `projects.<p>.requiredChecks` names checks a verify run must leave output of; a hand-back or ship lacking one is refused.
  [spec](../openspec/specs/protocol/spec.md#requirement-a-projects-required-checks-leave-output)
- **Report template** — a hand-back owes its sections. [spec](../openspec/specs/protocol/spec.md#requirement-a-hand-back-carries-a-report-template)
## Review · [spec](../openspec/specs/review/spec.md) · [code review](features/code-review.md)
- **Review threads** — Each is fixed, declined with why, or asked. [spec](../openspec/specs/review/spec.md#requirement-the-brief-routes-each-thread)
- **Drafted replies** — Read first, posted as you pick. [spec](../openspec/specs/review-actors/spec.md#requirement-drafted-replies-are-a-file)
- **Actors on a request** — Each actor, moment and setting has one written outcome. [spec](../openspec/specs/review-actors/spec.md)
- **Take over** — A new task can take over an open review request. [spec](../openspec/specs/review/spec.md#requirement-resume-takes-over-a-request)
- **Infrastructure waits** — A red pipeline goes back to its session unless the host blames infrastructure; a `wait` probes on, then stops.
  [spec](../openspec/specs/review/spec.md#requirement-a-red-round-goes-back-to-the-session)
  [spec](../openspec/specs/infra-wait/spec.md#requirement-infrastructure-failures-are-waited-out)
  [spec](../openspec/specs/review/spec.md#requirement-pipeline-status-is-one-of-jagts-five-words)
  [spec](../openspec/specs/infra-wait/spec.md#requirement-a-session-waits-out-a-dependency-that-is-down)

## Runtime · [spec](../openspec/specs/runtime/spec.md) · [session host](features/session-host.md)
- **Viewer detaches** — A closed viewer never stops a session. [spec](../openspec/specs/runtime/spec.md#requirement-the-backend-owns-no-terminal)
- **Copies** — `instance start <name>`: a copy beside the live jagt. [spec](../openspec/specs/instances/spec.md#requirement-copies-are-isolated)
- **Revive after a restart** — Sessions return where they were, owing what they were told; a report lost in the downtime is asked once.
  [spec](../openspec/specs/runtime/spec.md#requirement-what-jagt-revives-it-re-enters) [spec](../openspec/specs/instruction-ledger/spec.md)
  [spec](../openspec/specs/session-brief/spec.md#requirement-a-restart-asks-for-the-report-it-may-have-lost)
- **Stop ends sessions** — SIGTERM with `onStop: end` ends each live session as gone; next start goes on. [spec](../openspec/specs/shutdown/spec.md)
- **Cold prompts** — Past the cache or context limit a prompt starts fresh; its badge says when. [spec](../openspec/specs/cold-prompts/spec.md)
- **Open in your editor** — Open a worktree or diff in your editor. [spec](../openspec/specs/platform/spec.md#requirement-the-editor-is-a-launcher)
- **Pinned servers** — A session loads jagt's MCP server and the ones you pin, none of yours. Keys: `claude.mcpConfig`, `disabledPlugins`.
  [spec](../openspec/specs/runtime/spec.md#requirement-a-sessions-servers-can-be-pinned)

## Session brief · [spec](../openspec/specs/session-brief/spec.md)
- **Your own brief** — What jagt tells a session at each step is a section of `roles/session/brief.md.dist`; copy it to edit one.
  [spec](../openspec/specs/session-brief/spec.md#requirement-the-brief-is-a-file-you-may-copy)
- **Autoplan** — A session plans first, unasked, when its task is large or unclear. Key: `orchestrator.agent.autoplan.enabled`, off by default.
  [spec](../openspec/specs/session-brief/spec.md#requirement-autoplan-plans-before-the-first-edit-when-a-criterion-holds)
- **Visualize** — A task worth a picture gets one before its edits; a Mermaid fence that fails to parse refuses the plan. Key: `agent.visualize`.
  [spec](../openspec/specs/session-brief/spec.md#requirement-visualize-judges-whether-a-task-is-worth-a-picture)
- **Diagnose** — A session diagnoses a bug from facts and a control before code. Key: `orchestrator.agent.diagnose.enabled`, off by default.
  [spec](../openspec/specs/session-brief/spec.md#requirement-diagnose-finds-a-bugs-cause-from-facts-before-code)
- **Switch judgements** — A session says yes or no, with why, to each switch that is on, and the board shows it.
  [spec](../openspec/specs/session-brief/spec.md#requirement-a-session-judges-each-switch-that-is-on)
- **Parallel slices** — A session runs independent slices of a plan in different worktrees as parallel sub-agents, each given its slice only.
  [spec](../openspec/specs/session-brief/spec.md#requirement-a-session-spends-few-turns)

## Spec changes · [spec](../openspec/specs/spec-changes/spec.md) · [principles](../openspec/specs/principles/spec.md)
- **Spec change and fold** — A hand-back is refused until the task's spec change validates; a ship folds it into the specs in its commit.
  [hand-back](../openspec/specs/spec-changes/spec.md#requirement-a-hand-back-carries-a-valid-change) ·
  [ship](../openspec/specs/spec-changes/spec.md#requirement-a-ship-folds-the-change-into-the-specs)
- **Engineering gates** — Each gate: [spec](../openspec/specs/engineering/spec.md), [practices](practices.md), [stand](features/stand-engines.md),
  [test gates](../openspec/specs/test-gates/spec.md), [board-test isolation](../openspec/specs/board-test/spec.md).
- **Targeted tests derived from the build** — `testsFor` lists no path kind: modules, source sets and the tests a path reaches come from the
  build files and the tests' own literals. [spec](../openspec/specs/test-selection/spec.md)
- **Fitness functions in one file** — `fitness.yml` declares each in a reserved tree and each module's exposed packages; task `fitness` runs all,
  `fitnessRaises` fails a loosened row without a new `decision:`. [spec](../openspec/specs/fitness/spec.md) · [kinds](../ARCHITECTURE.md#the-kinds)

## Startup · [spec](../openspec/specs/startup/spec.md) · [agent seams](../openspec/specs/agent-seams/spec.md) · [server](features/server.md)
- **Install checks** — A missing part of the installation is refused at start, with no network. [spec](../openspec/specs/startup/spec.md)
- **One-line install** — `install.sh` and `install.ps1` install a verified jar and Java runtime per user; it starts with no checkout or project.
  [spec](../openspec/specs/release-artifacts/spec.md#requirement-one-line-installs-jagt-per-user)
- **Upgrade** — `upgrade` switches to a newer kept release and restarts on it under the launcher. [spec](../openspec/specs/board-verbs/spec.md)
- **One configuration file** — Options live in `jagt.yml`, a role's own in `roles/<id>/role.yml`; a misspelt key refuses the start.
  [spec](../openspec/specs/startup/spec.md#requirement-the-configuration-is-checked-as-written) · [keys](../openspec/specs/config-keys/spec.md)
- **Server image** — Yours adds tools, seed. [spec](../openspec/specs/readiness/spec.md) · [env](../openspec/specs/server-environment/spec.md)
- **Signed release** — SBOM, SHA-256 and signed provenance for the jar and the image. [spec](../openspec/specs/release-artifacts/spec.md)
- **One data folder** — State, records, tasks, clones and logs live under `~/.jagt/data`, or the folder `orchestrator.data` names.
  [spec](../openspec/specs/startup/spec.md#requirement-one-data-folder-holds-everything-jagt-writes)
- **Console logging** — `logging: console` writes each line as one ECS JSON object on stdout, no file. [spec](../openspec/specs/startup/spec.md)
- **Telemetry** — `telemetry.kind: otlp` sends one allow-listed event per state change and check run. [spec](../openspec/specs/startup/spec.md)
- **Values from the environment** — `${VAR}`, `${VAR:default}` and `${file:/path}` fill a value; `JAGT__a__b=value` sets the key `a.b`.
  [spec](../openspec/specs/startup/spec.md#requirement-a-value-may-come-from-the-environment-or-a-file)
- **Local reads** — A local model may map commands, else the cloud; a down one is a lost reach. Key: `orchestrator.assistant.local.endpoint`, off.
  [spec](../openspec/specs/agent-seams/spec.md#requirement-a-read-that-needs-no-tool-may-ask-a-local-model)
- **Codex and OpenCode agents** — `agent.cli: codex` or `opencode` runs sessions there, `opencode.reads`, off, a role's reads.
  [spec](../openspec/specs/agent-seams/spec.md#requirement-a-read-named-under-reads-runs-on-opencode)

## Task flow · [spec](../openspec/specs/task-flow/spec.md)
- **The life of a task** — statuses, verify, deploy check, acceptance workspace, start and plan first: [their own page](features/task-flow.md).
- **A real statechart** — Harel/SCXML: nested and parallel states, history, completion, choices. [spec](../openspec/specs/statechart/spec.md)

## Tracker events · [spec](../openspec/specs/tracker-events/spec.md)
- **Tracker writes as drafts** — A configured event moves and comments the ticket once; a person approves the draft, or the event posts.

## Unattended work · [spec](../openspec/specs/unattended-work/spec.md)
- **Auto-review, activity log, stops, custom jobs** — polls, status changes, halts, your cron calls: [their own page](features/unattended-work.md).

## Usage limits · [spec](../openspec/specs/usage-limits/spec.md)
- **Limits and spend** — warned once per period, a spend ceiling, the week's cost per accepted task: [their own page](features/usage-limits.md).
