# startup Specification

## Purpose
Holds what a start checks and refuses and where configuration lives; read it before adding a key or a startup check.

## Requirements

### Requirement: A bad install is refused at once, offline
A start SHALL refuse a missing or wrong setup with **every** problem at once, each naming the key that fixes it; a
tool only tidying up after a task (`lsof`, `pkill`) missing is said once and starts anyway. It checks nothing over
the network; `--orchestrator.startup-checks=false` skips the checks about the machine, never those of jagt's own files.
A `claude.command` bare name not on PATH is refused: the headless reads start it whichever `agent.cli` runs the tasks.
#### Scenario: Missing or wrong setup
- **WHEN** something the setup needs is missing or wrong, such as an unknown `agent.cli` or a moved `agentDisabledPlugins`, and you start jagt
- **THEN** it is refused with every problem at once, each naming its key: an unknown `agent.cli` its value, a moved one its new place
#### Scenario: Checks off, cases missing
- **WHEN** you start jagt with the checks off and no case file in its root
- **THEN** it is refused, naming the steps no case sends
#### Scenario: The board port is held
- **WHEN** another jagt or process listens on the board port, and you start jagt
- **THEN** it exits at once with one line naming the port, and logs no ERROR and no stack
#### Scenario: Linux with the platform unset
- **WHEN** you start jagt on Linux with the platform left unset **THEN** it starts with the Linux drivers
#### Scenario: A platform other than the machine's
- **WHEN** `platform` names an OS other than the one the machine reports, and you start jagt - **THEN** it is refused, naming both

### Requirement: Configuration lives in jagt.yml
Every setting SHALL live in `jagt.yml` at the repository root, copied from `jagt.desktop.yml.dist`, a starter of live keys with no
description. Every key is described in `docs/configuration/`, and nowhere else. `jagt.server.yml.dist` is a short server starter too.
`ORCHESTRATOR_CONFIG_FILE` SHALL name another file to read instead, one per environment, with no profile involved.
A role's own options SHALL live in its folder, `roles/<id>/role.yml` over its `role.yml.dist`, which describes them.
#### Scenario: Where a setting goes
- **WHEN** you ask where a setting goes
- **THEN** `jagt.yml` at the repository root, copied from `jagt.desktop.yml.dist`; a role's environments, model and runner go in its folder
#### Scenario: Legacy config.json
- **WHEN** jagt refuses to start over `config.json` - **THEN** it is no longer read, and the refusal prints the `jagt.yml` to write instead
#### Scenario: The server starter
- **WHEN** `jagt.server.yml.dist` is copied to `jagt.yml`
- **THEN** it sets `onStop: end` and `logging: console`, and each key's description is in `docs/configuration/` alone
#### Scenario: One file per environment
- **WHEN** a team keeps `jagt.stage.yml` and `jagt.prod.yml` and sets `ORCHESTRATOR_CONFIG_FILE` to one - **THEN** jagt reads that file alone

### Requirement: Some keys are re-read live
A command-line flag outranks the file. `projects`, `viewer`, `agent`, `worktree`, `codeReview`, `autoReview`, `master` and `tracker`
SHALL be re-read on every access; `agent.cli`, `tracker.workflow` and every other key need a restart.
#### Scenario: Changing the Master's mode
- **WHEN** you edit `roles.master.mode` while jagt runs - **THEN** the next read of it uses the new mode, with no restart

### Requirement: Every agent CLI reads the same rules
Whoever works **on** jagt, with any agent CLI, SHALL read the same `AGENTS.md` and reach the same MCP server.
See [components](../../../docs/rules/components.md#whoever-works-on-jagt-reads-the-same-file-and-reaches-the-same-server).
#### Scenario: Another agent CLI
- **WHEN** you open the repository with another agent CLI - **THEN** it gets the same rules and the same MCP server

### Requirement: The steps the Master leaves you are checked at start
`roles.master.mine` SHALL name only `task/master/MasterRight` steps, `TaskAction` ids or `GlobalCommand` ids (`command/master/MasterMineCheck`),
and in `act` `deploy` and `revert` both or neither (`startup/role/MasterCheck`); anything else SHALL refuse the start.
#### Scenario: A misspelled step
- **WHEN** `roles.master.mine` names a word that is no step and no verb - **THEN** the start is refused, naming the words there are
#### Scenario: Keeping deploy but not revert
- **WHEN** `roles.master.mine` names `deploy` without `revert` in `roles.master.mode: act`
- **THEN** the start is refused: both write the same shared branch

### Requirement: The Master is configured under its role
The Master SHALL be configured under `orchestrator.roles.master`, with `mode`, `model`, `brief` and `mine`. The old
`orchestrator.master` key SHALL still be read; `roles.master` wins field by field and the old key fills each field it leaves unwritten.
Reading the old key logs one deprecation line and is never a startup problem.
#### Scenario: Only the old key
- **WHEN** `jagt.yml` writes `master: {mode: act}` and no `roles.master` - **THEN** the Master acts, and one deprecation line is logged
#### Scenario: Both keys
- **WHEN** `jagt.yml` writes `master: {mode: act}` and `roles: {master: {mode: judge}}` - **THEN** the Master judges
#### Scenario: A partial role key
- **WHEN** `jagt.yml` writes `master: {mine: [plan, deploy, revert]}` and `roles: {master: {mode: act}}`
- **THEN** the Master acts and `mine` stays `[plan, deploy, revert]`

### Requirement: A role folder that cannot run a check is the board's
An enabled acceptance whose folder cannot run a check SHALL be one mark on the board's head, and no card stops. It cannot with
no environment, a flows driver jagt lacks, or a driver with no path or command; the mark SHALL end on the first read finding the folder fixed.
#### Scenario: Enabled with no environment
- **WHEN** `roles.acceptance.enabled` is true and the folder names no environment
- **THEN** the board's head names `roles/acceptance/role.yml`, and adding an environment ends the mark with no restart

### Requirement: The Master's token is written beside state.json
jagt SHALL write the Master's token to `master-token` beside `state.json`, mode 0600, never into the root.
A read-only root (an installed jar, a mounted config) still starts; a session's shell line naming that file SHALL be refused (`ToolGate`).
#### Scenario: A read-only root
- **WHEN** the root is read-only and the state folder writable - **THEN** jagt starts and the Master reaches `/mcp` with its token
#### Scenario: A session names the token
- **WHEN** a session's shell line names the token's path **THEN** `ToolGate` refuses it

### Requirement: A value may come from the environment or a file
A string in `jagt.yml` SHALL take `${VAR}`, `${VAR:default}` and `${file:/path}`, then `JAGT__a__b=value` SHALL set the key `a.b`.
A change in a variable or file a read used SHALL be picked up by the next one. A resolved value SHALL never be logged.
#### Scenario: A file fills a value
- **WHEN** a value is `${file:/run/secrets/x}` - **THEN** the key reads that file's content, trailing newline cut
#### Scenario: A variable overrides a key
- **WHEN** `JAGT__server__publicUrl` is set **THEN** it wins over `jagt.yml`'s `server.publicUrl`
#### Scenario: A variable that is not set
- **WHEN** a placeholder names an unset variable with no default - **THEN** the start is refused naming the key and the variable

### Requirement: One data folder holds everything jagt writes
jagt SHALL write `jagt/` (state and marks), `projects/`, `tasks/<task>/` (its worktrees, deploy and revert ones included),
`archive/`, `records/`, `memory/` and `logs/` under one data folder.
The folder is `orchestrator.data`, default `~/.jagt/data`, outside any checkout, overridden by `JAGT__orchestrator__data` or `ORCHESTRATOR_DATA`.
`jagt.yml` stays outside it. A project's `path` is used in place; a task in `state.json` keeps its recorded worktree.
#### Scenario: No data key
- **WHEN** jagt starts with no `orchestrator.data` and no `data/jagt/state.json` in the root
- **THEN** state, records, tasks, clones and logs are written under `~/.jagt/data` and nowhere else
#### Scenario: A data folder kept in the root
- **WHEN** jagt starts with no `orchestrator.data` and the root's `data/jagt/state.json` exists
- **THEN** that folder is used, never moved, and startup logs once its path, `orchestrator.data` and the command moving it
#### Scenario: A data folder inside a checkout
- **WHEN** jagt starts with a data folder inside a git checkout holding `AGENTS.md` or `CLAUDE.md`
- **THEN** startup names the path and `orchestrator.data` and goes on
#### Scenario: A repository elsewhere
- **WHEN** a project's path lies outside the data folder
- **THEN** it is used in place and a new task's worktree is cut under `tasks/<task>/worktrees/`
#### Scenario: A repository in a read-only folder
- **WHEN** a project's path lies in a folder jagt cannot write in
- **THEN** jagt starts, and a deploy or revert cuts its worktree under `tasks/<task>/worktrees/`
#### Scenario: A state from an older version
- **WHEN** the root, `~/.jagt` or the data folder itself holds the `state.json` of an older version
- **THEN** that folder alone moves, logged per file; a kept name is warned, its master token deleted, a moved clone's worktrees repaired
#### Scenario: A data folder that cannot be written
- **WHEN** the data folder is a file or read-only **THEN** the start is refused naming `orchestrator.data`

### Requirement: Logging is a seam, file or console
`orchestrator.logging` SHALL select where jagt logs: `file` (default) writes the backend log and the Master's feed under `logs/`;
`console` writes no log file. Each line, the Master's too, is one ECS JSON object on stdout: the event its message, each field a member.
Any other value SHALL be refused at start naming the key.
#### Scenario: Console logging
- **WHEN** `logging` is `console` and jagt logs a line with fields
- **THEN** stdout carries one JSON object for it with the event and every field, and no file is created under `logs/`
#### Scenario: An unknown value
- **WHEN** `logging` is `syslog` **THEN** the start is refused naming `orchestrator.logging`

### Requirement: The configuration is checked as written
The start check SHALL read `jagt.yml` as written and refuse what a read would drop or override in silence, every problem named with its key.
A reader that needs the file SHALL ask the configuration whether it exists, never the file system.
#### Scenario: A retired key
- **WHEN** `jagt.yml` holds a key nothing reads any more, such as `ui` or `openTerminalWindow`
- **THEN** startup refuses it naming `orchestrator.<key>`, why it went and the file to remove it from
#### Scenario: A config directory that shadows
- **WHEN** `./config/application.yml` exists in the working directory
- **THEN** startup refuses it: Spring reads it above `jagt.yml`, so it outranks every key it names
#### Scenario: An unknown view mode
- **WHEN** `viewer.viewMode` is neither `shared` nor `tab-per-task` - **THEN** startup refuses `orchestrator.viewer.viewMode` and lists the two modes
#### Scenario: A viewer session the host cannot address
- **WHEN** `viewer.session` names a session the terminal host cannot address
- **THEN** startup refuses `orchestrator.viewer.session` with the host's reason
#### Scenario: A channel the driver finds wrong
- **WHEN** a channel's driver reports a fault in its settings, such as a `command` channel with an empty argv
- **THEN** startup refuses `orchestrator.notifications.channels.<name>.<setting>`

### Requirement: A renamed or retired key is carried in the local configuration
A change renaming or retiring a `jagt.yml` key SHALL carry the local `jagt.yml` to the new key in the same commit. The commit gate
SHALL refuse it while the harness check names an old key the local `jagt.yml` holds, with its new key.
#### Scenario: An old key left in the local file
- **WHEN** the local `jagt.yml` holds `viewer.tmuxSession` after the rename to `viewer.session`
- **THEN** the harness check fails naming `orchestrator.viewer.tmuxSession` and `orchestrator.viewer.session`

### Requirement: A rung is checked at start
A start SHALL refuse a rung of `agent.tiers` whose `cli`, `model` or `effort` its driver does not accept.
The refusal names `orchestrator.agent.tiers[<n>].<key>`, its value and the accepted values.
A start SHALL refuse a `jagt.yml` still setting `agent.model`, naming `agent.tiers`.
#### Scenario: A rung its driver does not accept
- **WHEN** rung two holds `model: gpt` for `claude` - **THEN** the start names `orchestrator.agent.tiers[1].model`, `gpt` and the accepted models
#### Scenario: The retired model key
- **WHEN** `jagt.yml` sets `agent.model` - **THEN** the start is refused, naming `orchestrator.agent.model` and `orchestrator.agent.tiers`

### Requirement: Telemetry is a seam, off by default
`orchestrator.telemetry.kind` SHALL select where jagt reports its tasks: `none` (default) sends nothing; `otlp` sends OTLP/HTTP JSON log records.
The endpoint SHALL come from `OTEL_EXPORTER_OTLP_ENDPOINT`, any header from `OTEL_EXPORTER_OTLP_HEADERS`; `jagt.yml` holds neither.
Any other `kind`, or `otlp` with no endpoint variable, SHALL be refused at start naming the key or the variable.
A failed send SHALL never stop a task: it is an optional seam's lost reach.
#### Scenario: Telemetry unset
- **WHEN** `telemetry.kind` is unset or `none` **THEN** jagt opens no connection and sends no event
#### Scenario: No endpoint
- **WHEN** `kind` is `otlp` and `OTEL_EXPORTER_OTLP_ENDPOINT` is not set **THEN** the start is refused naming that variable
#### Scenario: An unreachable endpoint
- **WHEN** a send fails **THEN** no task stops and the head mark shows the endpoint host as an optional row, no header value
- **WHEN** the next send succeeds **THEN** the row leaves the mark

### Requirement: An event carries only the fields `jagt.yml` allow-lists
jagt SHALL send one event per task state change and one per check run, each with only the listed fields it has.
`orchestrator.telemetry.fields` SHALL list them from `taskId`, `ticketKey`, `project`, `state`, `check`, `result`, `durationMs`, `tokens`, `cost`.
Unset lists none.
No event SHALL carry free text, code, notes or a person's or company's name.
A field outside the set SHALL be refused at start naming `orchestrator.telemetry.fields`.
#### Scenario: A state change
- **WHEN** `kind` is `otlp`, `fields` lists `taskId` and `state`, and ABC-42 moves to REVIEW_PENDING
- **THEN** one event reaches the endpoint holding `taskId` and `state`, and no other field
#### Scenario: A check run
- **WHEN** `fields` lists `check`, `result` and `durationMs` and the build check of ABC-42 fails after 41 s
- **THEN** one event reaches the endpoint holding those three fields, and no task note or output line
#### Scenario: Fields unset
- **WHEN** `kind` is `otlp` and `fields` is unset **THEN** each event carries its name and time, and no field
#### Scenario: A field outside the set
- **WHEN** `fields` lists `notes` **THEN** the start is refused naming `orchestrator.telemetry.fields`

### Requirement: A key no record reads is refused at start
The start check SHALL refuse a key under `orchestrator` that no config record reads, in every section, naming the key, the file and the nearest known key beside it.
The known keys SHALL come from the config records: `ConfigFile`, each `@ConfigurationProperties` record at its prefix, and the top-level names a class reads by hand, listed in `spring-read-keys.txt`.
A key below a map, a list of scalars or a hand-read name SHALL be taken as written. A written null is no key. A retired key is named once, by its own reason.
#### Scenario: A misspelt key
- **WHEN** `jagt.yml` writes `projects.demo.basebranch`
- **THEN** the start is refused naming `orchestrator.projects.demo.basebranch`, the file and `orchestrator.projects.demo.baseBranch`
#### Scenario: A key near no known key
- **WHEN** `jagt.yml` writes `zzzzzzzz`
- **THEN** the start is refused naming `orchestrator.zzzzzzzz` and the file, with no nearest key
#### Scenario: A key below a bound record
- **WHEN** `jagt.yml` writes `infraWait.backof`
- **THEN** the start is refused naming `orchestrator.infraWait.backof` and `orchestrator.infraWait.backoff`
#### Scenario: A key below a role
- **WHEN** `jagt.yml` writes `roles.master.mdoe`, and `roles.audit.model`
- **THEN** the start is refused naming `orchestrator.roles.master.mdoe` and `orchestrator.roles.master.mode`, and not `roles.audit.model`
#### Scenario: A key inside a list
- **WHEN** `jagt.yml` writes `agent.tiers[0].modle`
- **THEN** the start is refused naming `orchestrator.agent.tiers[0].modle` and `orchestrator.agent.tiers[0].model`
#### Scenario: A key read by hand
- **WHEN** `jagt.yml` writes `livePort`, which no record holds and `spring-read-keys.txt` lists
- **THEN** the start does not refuse it
#### Scenario: A key a class reads by hand and the list lacks
- **WHEN** a main class reads a top-level `orchestrator` key that no record and no line of `spring-read-keys.txt` names
- **THEN** `ConfigReferenceTest` fails naming it
#### Scenario: A retired key is named once
- **WHEN** `jagt.yml` writes `agent.model`
- **THEN** the start is refused once, naming `orchestrator.agent.model` and `orchestrator.agent.tiers`
#### Scenario: A renamed key
- **WHEN** `jagt.yml` writes `tmuxSocket`, renamed to `tmux.socket`
- **THEN** the start goes on and notes `orchestrator.tmuxSocket` once, with its new name
