# board-verbs Specification

## Purpose
Holds which verbs a card offers and how a command reaches the core; read it before adding a verb or a command.

## Requirements

### Requirement: Verbs come off the wire in groups
Per-task verbs SHALL come from `Move.actions()`, a row per `TaskAction.Group`; a hint's text lives in `command/CommandReference` alone.
A renamed verb still answers to its old spelling, unadvertised (`TaskAction.RENAMED`). A hint names the Session tab or a board verb, never `focus`.
#### Scenario: Which buttons change something
- **WHEN** the human reads a card's buttons
- **THEN** the top row moves the task on; the bottom row only looks; restarts wait behind the overflow
- **AND** the Session tab holds `refresh` (MCP `refresh_files`)

### Requirement: A plan and a repository request have their own verbs
`approve-plan` SHALL replace the CLI plan mode's approval dialog and its go-ahead hint. `add-repo` SHALL replace the answer typed to a session
asking for a repository: highlighted in place of `focus` while that request stands, no mark. Typed `add-repo <ticket> <project>` names the repository
and `remove-repo <ticket> <project>` the one to drop, neither with a button; the project is an optional parameter of the action's one endpoint.
#### Scenario: A plan or a repository waits
- **WHEN** a task is at `PLAN_PENDING`, or its session asked for a configured project it lacks
- **THEN** its top row offers `approve-plan`, or `add-repo` on the NEEDS INPUT card; no other status or question does

### Requirement: Commands are two declarations
A verb a task owns SHALL be a `flow/capability/TaskAction` row gated by `Move`, run by `CommandService`; one no task owns is a
`command/GlobalCommand` bean
(`command/*`, collected by `GlobalCommands`) running itself. It declares the board part it opens typed alone and its tab (`offeredOn`).
`CommandReference` renders `help` and the palette's verb list. A launch creating no task is refused.
#### Scenario: Reports
- **WHEN** the human runs `stats`, `master` or `finished`
- **THEN** `stats` splits each open task's time: human, agent, host
- **AND** `stats` counts per task the moves a human made, `BY YOU`
- **AND** `stats` adds a `COLD` column, starts that read no cache as `3/40`, `?` where usage has no cache field
- **AND** `stats` ends with delivery over finished tasks: median and p85 per stage (`taken`, `request`, `approved`, `deployed`, `done`)
- **AND** it adds the share approved at first review, the share of rounds ending in a deploy, and stops by reason, each counted when set
- **AND** `master` the Master's verdicts the human overrode: passed then reverted or never deployed, failed then deployed
- **AND** `finished` every retired task with its status log, their median, the same split
#### Scenario: A verb typed alone
- **WHEN** the human types `do` alone **THEN** the launch row takes the focus

### Requirement: Every command goes through one endpoint and one dialog
`GET /api/commands/{id}` SHALL serve any report, `POST` run any other or a report sent a body (`replies` posts picked blocks); no command
but the launch row's pickers (`POST /api/tasks`) gets its own endpoint, a GET never starts a task. A report opens in a `<dialog>` over the board,
never a page. One about one task (`aboutOneTask`) gets no bar button, no tier 2 offer, and one line typing into that session
(`POST /api/tasks/say`): not a verb, the only control there.
#### Scenario: Closing
- **WHEN** the human presses Escape, the button, or the dimmed area **THEN** the dialog closes

### Requirement: Tier 1 is grammar, tier 2 only proposes
Tier 1, a parsing palette line or a board button, SHALL stay LLM-free. Tier 2, `surface/board/task/NaturalLanguageDispatch`, sends ⌘K free text
via `POST /api/interpret` to a model proposing one grammar command, validated (task and verb exist) and run through `CommandService`: never more than
a button. The call is stripped (`--strict-mcp-config --mcp-config '{"mcpServers":{}}'`, no `--setting-sources`), interpretation first.
#### Scenario: A proposal names no real verb
- **WHEN** the model proposes a missing task or verb **THEN** nothing runs

### Requirement: Rules live behind the controller
`service/CommandService` SHALL validate against `Move` first; `service/TaskLauncher` starts a task; controller and
palette own no rules. A refusal's sentence is the whole answer; one a caller acts on carries a `flow/view/Refusal.Code`, grown only when something
branches on it. No tools facade: each MCP tool group under `surface/mcp/tools` declares its own.
#### Scenario: A stale tab
- **WHEN** a stale tab sends a verb `Move` no longer allows **THEN** a sentence refuses it, not a git error

### Requirement: A git case the session can work has a verb
`hand-off` SHALL say the task's standing git cases to its session through `SessionTyping.say`, one block per repository: the task branch, the
shas, the worktree and the command to run. A case is a deploy push the host rejected, a branch diverged from its remote, or a conflict waiting
in a deploy or revert worktree. It is typed, with no button, offered from every started status, and the Master holds it in every mode.
A refusal never tells the human to run git: it names the facts and `hand-off`.
#### Scenario: A deploy push the host rejected
- **WHEN** ABC-42's deploy push was rejected because the deploy branch moved and the human types `hand-off ABC-42`
- **THEN** its session is told the deploy worktree, the branch and `git merge origin/<deploy branch>`
- **AND** the Master in `judge` or `act` may press it too
#### Scenario: Nothing to hand
- **WHEN** `hand-off ABC-42` and no repository of it stands in a git case
- **THEN** it is refused, saying so, and the session is told nothing

### Requirement: Keys reach a session by name
The Session tab SHALL carry a row of keys: Esc, the four arrows, Tab, Space, Enter, 1 to 9, Ctrl-C, Ctrl-U. A press (`POST /api/tasks/key`) names one
`WindowInput.Key`, a fixed set the server validates; the host presses it as a key, never as typed text. The row is no verb.
#### Scenario: A menu is answered
- **WHEN** the human presses Down, then Enter, on a running session's Session tab
- **THEN** each key reaches the session's window once, in that order
#### Scenario: A name outside the set
- **WHEN** a request names a key that is not in the set **THEN** it is refused and nothing reaches the session
#### Scenario: No agent runs
- **WHEN** a key is pressed for a task whose window holds no running agent
- **THEN** a sentence says so and nothing is sent

### Requirement: A shell line is typed behind the CLI's escape
`run` SHALL replace typing the CLI's shell escape into the say field: a `Move.actions()` row of group `session`, drawn on the Session tab
beside Send and on no card. The line is typed behind the escape `AgentLaunch.shellEscape` names, into a warm or a cold session alike, never relayed
as words under the brief. A runtime naming none offers no `run`.
#### Scenario: A warm session
- **WHEN** the human runs `ls` on a running Claude session's Session tab
- **THEN** `!ls` is typed into its window and Enter pressed
#### Scenario: A cold session
- **WHEN** the session has lost its cache and the human runs `ls`
- **THEN** `!ls` is typed into its window; `task_context.md` is not written
#### Scenario: A CLI without a shell escape
- **WHEN** the session's CLI names no shell escape
- **THEN** the task offers no `run` and the Session tab shows no Run button

### Requirement: A shell line is its own argument and never logged
The Master SHALL hold `run` like every human verb (`press_task`, its line in `line`, never in `project`);
a verb taking no line refuses one, and `run` refuses a project. The log keeps that a line ran and its length, never the line.
#### Scenario: What the log keeps
- **WHEN** a line runs
- **THEN** one log line names the task and the line's length, and holds no part of the line
#### Scenario: The line has its own argument
- **WHEN** `run` is pressed with a line **THEN** the line arrives as `line` and `project` stays empty
#### Scenario: A project is not a line
- **WHEN** a project is named for `run`, or a line for any other verb
- **THEN** it is refused and nothing is written

### Requirement: A board-wide stop halts all work until your lift
`stop`, a `GlobalCommand` with one confirm, SHALL interrupt each working session with its runtime's interrupt, leaving it in tmux.
It sets the flag `board-stopped` beside `state.json`. While it stands no job runs, intake included, and `act` reads `judge`, `jagt.yml` untouched.
The Master in `act` may press `stop`; only the human's `unstop` ends it, and a stopped board puts the Master in `judge`.
#### Scenario: You stop the board
- **WHEN** you run `stop` and confirm while ABC-42's session works and ABC-43's waits at its prompt
- **THEN** ABC-42's session is interrupted and ABC-43's is left alone, both still in tmux
- **AND** no job or intake run starts, and the Master judges only
#### Scenario: You decline
- **WHEN** you run `stop` and decline the confirm **THEN** nothing is interrupted or paused
#### Scenario: A restart while stopped
- **WHEN** jagt restarts with the flag standing **THEN** it starts stopped, the mark shows, and no job runs
#### Scenario: You lift it
- **WHEN** you press the mark or run `unstop`
- **THEN** jobs and intake run again, the Master reads its configured mode, and sessions take their next prompt

### Requirement: The stop is one mark on the board's head
The header SHALL carry one `.chip.paused` `‖`, dashed, its hover the time of the stop in UTC; pressing it runs `unstop`. It replaces pausing each
started task by hand and wears the pause's mark, for the human chose it; the legend shows it on its own row.
#### Scenario: The mark
- **WHEN** the board is stopped
- **THEN** the header shows `‖ board stopped` as a `.chip.paused` and every card stays readable
#### Scenario: The tab icon
- **WHEN** the board is stopped and nothing else is broken
- **THEN** the tab icon stays unmarked, for a stop the human chose is not a break

### Requirement: The head's role marks come from the roles
`/api/tasks` SHALL carry `chips` `{key, verb, kind, at, detail}` from `HeaderChips` beans, never a role's field.
`MasterChips` gives none without `roles/master`; `key` is a catalog word.
`kind` `NOTE`, `PAUSED` (you stopped it), `STALLED` (jagt did) or `BAD` draws `.chip`, `.chip.paused`, `.chip.stalled` or `.chip.bad`.
Its hover is `key.tip`, then `detail`; a `verb` makes it a button running it; the glance reads broken on `STALLED` or `BAD`.
#### Scenario: The Master acts, or is not installed
- **WHEN** the Master is installed and its mode is `act`
- **THEN** `chips` holds one `NOTE` entry without a verb, and the head shows its plain chip
- **WHEN** `roles/master` is absent **THEN** `chips` holds no Master entry and the head shows none
#### Scenario: Act stopped itself, the board is stopped
- **WHEN** three bad endings stopped act
- **THEN** `chips` holds a `STALLED` entry with verb `act`, drawn `.chip.stalled` `■`, and pressing its button runs `act`
- **WHEN** the human stopped the board
- **THEN** `chips` holds a `PAUSED` entry with verb `unstop` and the moment of the stop, installed Master or not, drawn `.chip.paused` `‖`
#### Scenario: A start a restart cut short
- **WHEN** `pending-starts.json` holds `ABC-42` and `tighten the parser`, and no task has that key
- **THEN** `chips` holds one `start-interrupted` entry, `BAD`, without a verb, its `detail` naming the key and the words, drawn `.chip.bad`
- **AND** the entry ends once `resume ABC-42` or `resume ABC-42 discard` ran, or a task `ABC-42` exists
#### Scenario: A start held for memory
- **WHEN** `pending-starts.json` holds `ABC-42` waiting for memory, and no task has that key
- **THEN** `chips` holds one `start-waiting` `NOTE`, no verb, not `start-interrupted`; its `detail` names key and reason; it ends once the start ran

### Requirement: The editor verb is `code`
The verb opening a task's worktrees in the configured editor SHALL be `code`, its MCP tool `open_code`, its capability `capability/code`.
The retired spelling `ide` still answers, unadvertised (`TaskAction.RENAMED`). It launches the external editor (`editorCommand`), and with none
configured launches nothing and says the viewer holds the code. Typed, it selects the Code tab; no card draws a button for it.
#### Scenario: The old spelling is typed
- **WHEN** the human types `ide ABC-42` **THEN** it runs `code ABC-42`

### Requirement: Upgrade is offered while a newer verified release is kept
`upgrade`, a `GlobalCommand` declaring itself `available`, SHALL be listed only while the release check holds a kept, verified release
newer than the running one. Pressed, it points `current` at it. Started by the launcher (`JAGT_LAUNCHER` set), jagt then stops gracefully with
exit code 75 and replies `restarting on <v>`; otherwise nothing exits and the reply is `restart to run <v>`.
A refused switch is shown named. It replaces nothing on a card: no task owns it. The Master never presses it.
#### Scenario: A newer release is kept
- **WHEN** the release check has kept and verified a newer release
- **THEN** the palette and `help` list `upgrade`; with none kept they do not, and typed it is refused
#### Scenario: Upgrade is pressed, or refused
- **WHEN** the human runs `upgrade` for a kept `0.25.0` in a jagt the launcher started
- **THEN** `current` names `0.25.0`, the reply says `restarting on 0.25.0`, and jagt stops gracefully with exit code 75
- **AND** the launcher starts `0.25.0`
- **WHEN** the human runs `upgrade` for a kept `0.25.0` in a jagt the launcher did not start
- **THEN** `current` names `0.25.0`, jagt keeps running, the reply says `restart to run 0.25.0` and `upgrade` is no longer listed
- **WHEN** the kept jar no longer matches its checksum
- **THEN** `current` is unchanged, jagt keeps running and the reply names the refusal, `MISMATCH`

### Requirement: A stop says its cause once and what lifting it does
A stopped card SHALL name its cause once, on its stop badge; its title stays the task's own and its hint repeats no cause.
`Lift stop` SHALL say in its hover what the task does next.
#### Scenario: A card stopped on SHIPS
- **WHEN** ABC-42 is stopped on SHIPS
- **THEN** its badge reads `lift the stop — ships with no new note` and neither its title nor its hint repeats that reason
- **AND** hovering `Lift stop` says that auto-review and the arbiter may move the task again

### Requirement: Rare verbs stand behind one overflow
A card SHALL lead its row with the highlighted move. Verbs marked `rare` SHALL stand behind one `⋯` overflow, each with its key.
A rare verb that is the highlighted move stands on the card. Keys and the palette run an overflow verb as any other.
#### Scenario: A deployed task is open
- **WHEN** a deployed task's card is open **THEN** `Restart agent` is behind the overflow, one press from the card, and `Revert` with it
#### Scenario: Revert is the highlighted move
- **WHEN** `Revert` is the highlighted move **THEN** it stands on the card, not behind the overflow
