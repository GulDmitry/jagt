# instances Specification

## Purpose
Holds how several jagt instances run at once without sharing a file, a port or a repository; read it before changing a path or a port.

## Requirements

### Requirement: Copies are isolated
`orchestrator.instance` SHALL name the instance, `live` by default, read from `--orchestrator.instance` or `ORCHESTRATOR_INSTANCE` alone.
`live` SHALL keep its folders, port and tmux server.
A copy SHALL write only under `~/.jagt/instances/<name>/`: data folder, state, logs, records, master token and its own `jagt.yml`.
A copy SHALL use the tmux server `jagt-<name>` and never migrate an older state folder.

#### Scenario: A copy starts beside the live instance
- **WHEN** a copy named `t1` starts while `live` runs
- **THEN** it writes under `~/.jagt/instances/t1/`, its tmux calls carry `-L jagt-t1`, and nothing of `live`'s folders changes

### Requirement: One live instance works on a repository
A project named by path SHALL carry one lock file, `jagt-instance.lock`, in the folder its checkouts share, holding the
instance and the process. A second live instance on that repository SHALL be refused, and a dead holder's lock reclaimed.
Governs: `orchestrator-backend/adapter/src/main/java/dev/jagt/orchestrator/adapter/host/RunningProcesses.java`

#### Scenario: Two instances on one repository
- **WHEN** an instance holds a repository's lock with a live process and another starts on that repository
- **THEN** the second is refused naming the holder; a lock whose process is gone is taken over

### Requirement: A copy is started and ended by two commands
`java -jar jagt-run.jar instance start <name>` SHALL start the staged jar as a copy on a free loopback port and print the port once `/state` answers.
The copy's own `jagt.yml` SHALL open no window, show no banner and reach no tracker or code host, with `onStop: end`.
`instance stop <name>` SHALL end the process named by its pid file, only when its command line names that copy, and remove the copy's folder.
Neither accepts `live`. `--in <folder>` SHALL replace `~/.jagt/instances` for both.

#### Scenario: Two copies at once
- **WHEN** `t1` and `t2` are started
- **THEN** each prints its own port, never 8290, and each answers `/state` from its own folder

#### Scenario: A copy is stopped
- **WHEN** `instance stop t1` runs
- **THEN** its process is gone and its folder is removed; `t2` and `live` are untouched

#### Scenario: A reused pid
- **WHEN** the pid file names a process whose command line is not that copy's
- **THEN** the process is left running and the folder is removed

### Requirement: A copy is refused where it would share
A start whose instance is not `live` SHALL be refused, with every problem at once and each naming its key, for any of these:
- `server.port` is 8290 or not above 0.
- The data folder is, holds or lies in the live data folder, or `state-file` lies there.
- The config file is the root's `jagt.yml`.
- `tmux.socket` is empty, `multiplexer` is `herdr` or `supervisor` is `launchd`.
- `terminal` or `notifier` is not `none`.

The name SHALL be 1 to 31 of `a-z`, `0-9` and `-`.

#### Scenario: A copy on the live port
- **WHEN** a copy starts with `server.port` unset
- **THEN** it is refused naming `server.port`

#### Scenario: A copy on the live folder
- **WHEN** a copy's `orchestrator.data` is the live data folder
- **THEN** it is refused naming `orchestrator.data`

#### Scenario: A copy that opens a window
- **WHEN** a copy's `terminal` is `kitty`
- **THEN** it is refused naming `orchestrator.terminal`

#### Scenario: The live instance
- **WHEN** the instance is `live`
- **THEN** none of these checks applies

### Requirement: A board a test starts ends with its starter
A board a test starts as a copy SHALL end when the process that started it ends, killed or not.

#### Scenario: A process a test starts ends with its starter
- **WHEN** the test JVM that started a board is killed or ends
- **THEN** the board's process ends (`CopyStartLifetimeTest`)

### Requirement: A copy runs no Master
The copy's own `jagt.yml` SHALL set `roles.master.mode` to `off` and `roles.master.mine` to an empty list,
so the start check finds every required choice.

#### Scenario: A copy's config names every required choice
- **WHEN** a copy is started
- **THEN** its `jagt.yml` sets `roles.master.mode` to `off` and `roles.master.mine` to an empty list
