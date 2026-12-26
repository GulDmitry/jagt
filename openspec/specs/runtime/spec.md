# runtime Specification

## Purpose
Holds how jagt runs agent sessions, their terminals, hooks and leftovers; read it before touching a terminal or a process.

## Requirements

### Requirement: The backend owns no terminal
The backend SHALL own no terminal, and no terminal UI SHALL come back. It MUST NOT automate a GUI or keystrokes. Agent terminals SHALL be windows in a
session host (the `port/terminal` window roles, tmux by default, herdr by key), one kitty window attached. Closing the viewer SHALL only detach;
killing SHALL be explicit: `done` or `close_task_tab`.
#### Scenario: An agent terminal opens, or the viewer closes
- **WHEN** jagt starts an agent session **THEN** it runs in a session-host window, viewed through the one attached kitty window
- **WHEN** the viewer window is closed **THEN** the session keeps running until `done` or `close_task_tab`

### Requirement: One name is one tmux window
Opening a window SHALL first kill any same-named one; liveness SHALL be the child processes of `#{pane_pid}`. An exited agent's window SHALL close
after showing its tail 15s; an interactive shell MUST NEVER be left in it.
#### Scenario: The agent exits
- **WHEN** the agent process in a window exits **THEN** the window shows its tail for 15s, holding no process, and closes, leaving no shell behind

### Requirement: An unreadable window list decides nothing
A missing session or server SHALL list none; any other failed `list-windows` SHALL be unknown: a job or the watchdog decides nothing, a pressed verb
is refused. A job run SHALL list windows and the process table once for all its tasks (`ReadScope`); an opened, closed or pressed window relists.
#### Scenario: The windows cannot be listed
- **WHEN** tmux cannot list the session's windows for any cause but a missing session or server
- **THEN** jagt opens, closes and renames no window, logs `tmux windows unreadable` with the cause, and opens no second window beside one that exists

### Requirement: What jagt revives it re-enters
A session jagt revives SHALL re-enter (`AgentLaunch.reviveCommand`, Claude `--continue`): a lost tmux server costs the window, not the context. A
human's `respawn` SHALL be fresh, as SHALL a review round (`SessionRelay.relayFresh`). So SHALL a relay past the cache lifetime
(`AgentTranscript.pastCacheLifetime` from `Session.idleSince`), read as it is sent.
#### Scenario: The tmux server is lost, a relay comes late, or a round comes early
- **WHEN** jagt revives a session after its tmux server died - **THEN** the revived session re-enters with `--continue`
- **WHEN** jagt revives a session whose worktree holds no conversation (its repository left the task)
- **THEN** the session starts fresh, since `--continue` there exits
- **WHEN** a relay comes after the cache lifetime
- **THEN** the session starts fresh from the current `task_notes.md`, on the model its `next-model:` line names
- **WHEN** a review round comes within the cache lifetime, a headless run wrote after the session, or `respawn` runs **THEN** the session starts fresh

### Requirement: A fresh start reads the notes
A fresh start SHALL read `task_notes.md`, rewritten every hand-back and capped (`TaskNotes`). It SHALL run the CLI, model and effort of the session's
rung of `agent.tiers`, except that a `next-model: <name>` line of the notes names the model. A name outside the allowed models SHALL refuse the
hand-back as `validation`. The allowed models are those of the rung's driver (`AgentRuntime.models()`).
#### Scenario: The notes or the config name a model, or another rung's CLI runs
- **WHEN** the first rung of `agent.tiers` is `claude`, `sonnet`, `medium` and a task starts
- **THEN** its session launches with `--model sonnet` at effort `medium`
- **WHEN** a hand-back follows `next-model: gpt` - **THEN** it is refused as `validation`, naming the allowed models
- **WHEN** the notes say `next-model: opus` and the rung's model is `sonnet` - **THEN** the session launches with `--model opus`
- **WHEN** a lift restarts the session on a rung naming `codex` - **THEN** the session runs in `codex` from the same `task_notes.md`
- **WHEN** a session runs on a rung naming `codex` while `agent.cli` is `claude`
- **THEN** `codex`'s driver reads its transcript, screen, files, provisioning and session log
- **WHEN** the lift writes that CLI's files - **THEN** the sandbox covers every worktree of the task and the git directory each shares
- **WHEN** `agent.tiers` is written and the running CLI lists no models - **THEN** the written ladder stands
#### Scenario: A fresh start begun after a relay carries the relayed round
- **WHEN** a review round is relayed and jagt starts the session fresh before the session reads it **THEN** `task_context.md` ends with that round

### Requirement: A detached launch gets its own session
A launch SHALL leave jagt's process group, which Ctrl-C reaches, and start with SIGINT at its default: `ProcessRunner.detachedFrom` runs it under
perl's `POSIX::setsid` with SIGINT reset, or under `setsid` without perl; both `exec`, so `destroy()` reaches the app.
#### Scenario: Ctrl-C stops jagt, jagt ignores SIGINT, or a detached binary is missing
- **WHEN** the human presses Ctrl-C in jagt's terminal, or jagt ignores SIGINT - **THEN** a detached app keeps running and stops on `kill -INT`
- **WHEN** `runDetached` launches a binary that does not exist - **THEN** the wrapper exits non-zero and the launch fails

### Requirement: kitty is one driver, not one per OS
`AbstractKittyTerminalDriver` SHALL hold remote control, the per-session socket, tabs, reveal and close; a platform subclass supplies `bringToFront()`
and `platformOptions()`: macOS an AppleScript raise and the Cyrillic `cmd+` keymap, `LinuxKittyTerminalDriver` nothing. `KittyTerminalDriver` SHALL
drive one dedicated instance through its per-session socket, each tab attached to tmux.
#### Scenario: jagt closes the viewer
- **WHEN** `closeViewerWindow` runs **THEN** the kitty instance is killed by its socket path

### Requirement: jagt's tmux calls can name their own server
With `orchestrator.tmux.socket` set, every tmux call jagt makes and every attach it hands a viewer SHALL carry `-L <socket>`; empty keeps tmux's
default server. The window bar, titles and mouse SHALL be set on jagt's session alone, never `-g`.
#### Scenario: A socket is named
- **WHEN** `tmux.socket` is `jagt` and a task window opens **THEN** each tmux call starts `tmux -L jagt`; the human's sessions keep their options

### Requirement: Every call a session needs is pre-approved
Claude Code's auto-mode classifier blocks calls not pre-approved: the backend SHALL make none; the committed root `.claude/settings.json` covers
sessions there. Every sub-agent worktree's generated `.claude/settings.local.json` MUST carry `enableAllProjectMcpServers: true`, `permissions.allow:
["mcp__jagt-orchestrator", "Bash(git:*)"]`, `agentAllowedTools` and, in `claudeMdExcludes`, each rule file above the worktree.
#### Scenario: A worktree setting is missing, changes, or lies under another project's rule files
- **WHEN** a worktree lacks either - **THEN** `ship` / `feedback` stall on an invisible prompt, or `git commit` freezes
- **WHEN** they change while a worktree already exists - **THEN** it keeps its old file until patched or re-created: only `initialize_task` writes it
- **WHEN** a folder above the worktree holds `CLAUDE.md`, `CLAUDE.local.md` or `AGENTS.md` - **THEN** the settings list it in `claudeMdExcludes`
- **WHEN** no folder above the worktree holds one - **THEN** the settings carry no `claudeMdExcludes`

### Requirement: The session compacts at 300k tokens
A Claude session SHALL compact at 300k tokens (`ClaudeAgentRuntime.COMPACT_AT_TOKENS`), set on the command too. Its settings SHALL carry
`autoMemoryEnabled: false` and `idleCompaction: false`: idle counts from the turn's end. They SHALL deny `AskUserQuestion`, so no dialog stands
between a relayed answer and the session.
#### Scenario: Worktree settings predate the limit
- **WHEN** older settings lack the limit **THEN** the command still sets it; the question dialog stays open there until the worktree is re-created

### Requirement: The worktree is trusted
`wireAgent` SHALL trust the worktree, replacing only `projects["<worktree>"].hasTrustDialogAccepted` in `~/.claude.json`
(`$CLAUDE_CONFIG_DIR/.claude.json` where set), under an OS file lock every jagt process takes. `AgentLaunch.beforeLaunch` SHALL check it right before
each launch line, writing a lost flag again up to three times.
#### Scenario: The config file is unparsable, the task is removed, or another jagt process writes
- **WHEN** `~/.claude.json` cannot be parsed, the task is removed, or another jagt process is writing it
- **THEN** the file is left alone, the worktree's entry is dropped, or this one waits, so no flag is lost
- **WHEN** the CLI dropped the flag between provisioning and launch **THEN** it is written again before the session starts

### Requirement: A session reports itself through its CLI's own hooks
A session SHALL report through its CLI's own hooks, never the model: `HookEndpoint` writes each line, a POST to `/api/agent/session/<state>` carrying
the worktree as `X-Working-Directory`. Each event's state SHALL be one line of the resource `hooks/<runtime>.properties`, not code. The payload adds
the session's log (else derived from the worktree), which gives last sign of life and spend (`AgentSpendReader`), and what STARTED it.
#### Scenario: A runtime has no hook resource, or the CLI sends no payload
- **WHEN** a runtime has no `hooks/<runtime>.properties` **THEN** no hook is written for it
- **WHEN** a hook fires without a payload **THEN** it costs a detail, never the report

### Requirement: What jagt answers a hook, the harness reads
The hook SHALL print jagt's answer. Three hooks are answered: `gate=PreToolUse`, scoped to the shell tool and the file-writing tools (it holds writes
while a plan waits, [task-flow](../task-flow/spec.md)); `turn-end=Stop`; and `prompt-gate=UserPromptSubmit`, answered by
[cold-prompts](../cold-prompts/spec.md). A session is never launched in its CLI's own plan mode. It shows the human alone a round handed to the Master
(`AgentWords.toldTheHuman`).
#### Scenario: A hook is unanswered, or a turn ends
- **WHEN** `gate`, `turn-end` or `prompt-gate` cannot reach jagt **THEN** none refuses anything

### Requirement: A turn end refuses what it leaves unreported
`turn-end` SHALL refuse once a turn that leaves the agent's move unreported (`Move.endsUnreported`); reported means `update_agent_status` since the
turn began, recorded on the task, so a read call is none and a restart changes nothing. It SHALL also refuse once a turn that changed the tree and
reported nothing (`TurnTree`), at every status but REVERTED, DEPLOY_CONFLICT and DONE.
#### Scenario: A turn ends
- **WHEN** a turn at DEPLOYED ends with the tree changed and nothing reported
- **THEN** the end is refused once, and the second end on the same tree passes
- **WHEN** a turn at DEPLOYED ends with the tree as the last end left it **THEN** the turn ends
- **WHEN** a turn edits and reports, and the next turn at PLAN_PENDING only reads
- **THEN** the next turn ends: every end, reported or sent on, records the tree the next is measured from
- **WHEN** a turn at IN_PROGRESS began, called `list_tasks` and ends, before or after a restart
- **THEN** the end is refused once, asking for `IN_PROGRESS` and then the next step in that same turn

### Requirement: A start after compaction is answered with the task
After a compaction the start SHALL be answered with the task key, branch, title, board status and last report: open question, else status message.
#### Scenario: A session starts after compaction
- **WHEN** a start report follows a COMPACTION and the task holds `outcome=progress — v3 routes done`
- **THEN** the answer names its brief, the task as its branch and `your last report: outcome=progress — v3 routes done`
- **AND** every other report is answered empty

### Requirement: jagt reaps a worktree's processes
A session's language servers outlive its CLI. jagt SHALL reap every process whose cwd is in the worktree, and its descendants
(`LsofWorktreeProcesses.reap`), on `done` and when `SessionEndings.endIfIdle` ends an idle session.
`orchestrator.claude.disabledPlugins` SHALL write `enabledPlugins: {"<name>": false}` into worktree settings, default empty.
#### Scenario: A session ends, works on or is relayed
- **WHEN** `done` runs **THEN** every process whose cwd is in the worktree is killed
- **WHEN** a REVIEW_PENDING session last signed past the cache lifetime, with its status not watched or its report `WAIT`
- **AND** it has no open question and no draft
- **THEN** its window closes, its processes are reaped and no alarm shows
- **WHEN** an idle session of a task in two repositories ends **THEN** the processes of both worktrees are reaped
- **WHEN** a session is IN_PROGRESS without a `WAIT` report, is within the cache lifetime, has an open question or a draft **THEN** it runs on
- **WHEN** a relay reaches a task whose session was ended **THEN** a fresh session starts from `task_notes.md`
- **WHEN** a process the session started has another cwd **THEN** it is killed with the session

### Requirement: A line in the agent file names its gap
A REVIEW_PENDING SHALL be refused past 3 lines the task added to the repository's agent files (`AgentFiles.projectAgentFiles`). It SHALL be refused
while `task_notes.md` holds fewer `agent-file:` lines.
#### Scenario: Two lines added, one named
- **WHEN** a hand-back follows two added lines and one `agent-file:` line **THEN** it is refused, as when git cannot count

### Requirement: A waited-on command leaves no process behind
A command jagt waits on (`ProcessRunner.run`) SHALL be killed with every descendant when its timeout passes, when the wait is interrupted and when
jagt stops. One starting after jagt stopped SHALL be killed at its start. A detached launch SHALL be left running: it outlives jagt by design.
#### Scenario: A headless run times out, or jagt stops mid-run
- **WHEN** a command times out while a child it spawned is still running **THEN** the command and the child are both killed
- **WHEN** jagt stops while it waits on a command, or a command starts after it stopped
- **THEN** the command is killed, and its caller is told it was stopped (`Processes.Stopped`), never an exit code to judge

### Requirement: A session's servers can be pinned
With `orchestrator.claude.mcpConfig` set, a session SHALL start and revive with jagt's and that file's servers alone.
#### Scenario: A pinned stand
- **WHEN** `mcpConfig` names a local host's server file **THEN** the session reaches jagt and that host alone

### Requirement: Silence recovery relays the notes' next step
Where silence recovery restarts a session with no untaken review round, jagt SHALL relay the `Next:` line of `task_notes.md`. It relays on the running
or re-entered session and replaces the context file; the stale context never goes out on a fresh start. A relay identical to the previous one is not
sent twice (`SilentTurnRelay`, `StepRelay`). A notes file with no `Next:` line, or a task with an untaken round, keeps the restart on a fresh session
below the pending instruction.
#### Scenario: A silent turn after a progress report
- **WHEN** silence recovery opens a turn after a progress report and `task_context.md` holds an answer the session already applied
- **THEN** the `Next:` step of the notes is relayed on the running or re-entered session, the context file now holding it
- **WHEN** the next silent turn finds the same `Next:` step as the last relay **THEN** nothing is sent
- **WHEN** the notes hold no `Next:` line **THEN** the restart is the fresh session it was

### Requirement: A child process starts with one environment
`StartEnvironment` SHALL build every child process jagt starts: its directory and the same directory as its PWD, and the variables it
drops and adds. No other main class SHALL build a process or read or write its environment; jagt's own
environment SHALL be read through `HostMachine` (`env-read-owner`, `env-write-owner`, `process-builder-owner`).
A cgroup read and a process-table read (`Processes.process`) SHALL stay in `adapter/host` (`env-built-once`, a ratchet that only falls).
#### Scenario: A command runs in a worktree
- **WHEN** a command runs in ABC-42's worktree
- **THEN** the child's working directory and its PWD are that worktree
- **AND** it sees every variable the start added, such as `TMPDIR`
#### Scenario: A start drops and adds variables
- **WHEN** a start drops every variable whose name begins `CLAUDE` and adds `TMUX_TMPDIR`
- **THEN** the child sees no `CLAUDE*` variable and sees `TMUX_TMPDIR` as added
#### Scenario: A class builds a process itself
- **WHEN** a main class other than `StartEnvironment` calls `new ProcessBuilder` or edits the environment map of a process builder
- **THEN** `process-builder-owner` or `env-write-owner` fails naming it
- **WHEN** a main class other than `SystemHost`, `Executables`, `ProcessInputs` and `GuardsGateTask` calls `System.getenv`
- **THEN** `env-read-owner` fails naming it
