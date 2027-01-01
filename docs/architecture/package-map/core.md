# The package map: module core
Every package of module `core` as it stands on disk, one line each.
The other modules and the over-ten reasons are in [`package-map.md`](../package-map.md).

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
| `protocol/gateway` | core | the message gateway's contracts: ids, party, reason, receipt, case |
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
