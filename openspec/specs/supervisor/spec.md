# supervisor Specification

## Purpose
Holds the driver that keeps the staged jar running and restarts it; read it before changing the supervisor or its port.

## Requirements

### Requirement: A supervisor keeps the staged jar running
`orchestrator.supervisor` SHALL select the driver: `none` (default, nobody keeps jagt alive) or `launchd` (macOS, `adapter/macos`). A
driver on a machine it does not run on SHALL be refused at startup. The `launchd` driver SHALL run the staged `jagt-run.jar` as a per-user
agent restarted whenever it exits, and no suite SHALL install a real agent.
#### Scenario: The seam is chosen
- **WHEN** `supervisor` is unset, `none` or `launchd`
- **THEN** jagt starts as today, or with the agent driver; `launchd` on Linux, or without `launchctl`, is refused with its key

### Requirement: The board installs and restarts it
`supervise` SHALL write the agent for the staged jar and load it; it SHALL refuse a jar that is not the staged one, and `none`.
`restart` SHALL restart the installed agent; before `supervise` it SHALL say so. Neither is the Master's. A rebuilt running jar SHALL be told
as "press `restart`" where a supervisor stands. A staged jar whose link points at a newer build SHALL be told as a newer build staged,
not a corrupt running jar. A link missing while its watched file is unchanged SHALL raise nothing.
#### Scenario: A rebuilt jar
- **WHEN** a build rewrote the running jar and `supervisor` is `launchd`
- **THEN** the banner names the `restart` verb, and pressing it starts the new staged jar
#### Scenario: No supervisor
- **WHEN** the human presses `restart` or `supervise` with `supervisor` `none`
- **THEN** it is refused naming the key
#### Scenario: A staged jar link moves to a newer build
- **WHEN** jagt runs from the staged link and a later `stageJar` points it at another file
- **THEN** no ERROR is logged and the restart banner says a newer build is staged
#### Scenario: A staged jar link is missing while stageJar swaps it
- **WHEN** jagt runs from the staged link, the link is gone and the file it resolved to at startup is unchanged
- **THEN** no ERROR is logged, no banner shows and the watch tries again next minute
#### Scenario: The running jar's own file is rewritten or removed
- **WHEN** the file the running jar resolves to is rewritten or removed
- **THEN** the corrupt ERROR and the restart banner follow as today

### Requirement: A refused start is a page, not a log line
A start refused by a RuntimeException other than a taken port SHALL serve a page on the board's port, loopback alone.
It lists every problem, with `jagt.yml` in an editor.
Saving writes the file, keeps the previous one as `jagt.yml.bak`, closes the page and starts jagt again in the same process.
A request whose `Host` or `Origin` is not the loopback address of that port SHALL be refused.
#### Scenario: A problem is fixed on the page
- **WHEN** a start is refused with two problems and the human saves a corrected `jagt.yml`
- **THEN** the page listed both, the file is written, and jagt starts again without a new process
#### Scenario: A taken port
- **WHEN** the board's port is held by another process
- **THEN** no page is served and the start fails as before

### Requirement: A hand-started jagt gives the port to the agent
After `supervise` installed the agent, a jagt the agent did not start SHALL end through the exit seam once its answer is sent.
The answer SHALL say jagt comes back under the supervisor. A jagt the agent started SHALL NOT end, and its answer SHALL say so.
No suite SHALL end its own JVM.
#### Scenario: Pressed from a hand-started jagt
- **WHEN** `supervise` installs the agent and this process was not started by it
- **THEN** the answer says jagt comes back under launchd, and the exit seam is asked once
#### Scenario: Pressed again under launchd
- **WHEN** `supervise` runs in a process the agent started
- **THEN** the agent is written again, nothing exits, and the answer says jagt already runs under launchd

### Requirement: An unreadable jar is not a rebuilt one
A running jar that cannot be read, other than by its absence, SHALL raise no rebuilt banner. The read is logged and tried again.
#### Scenario: A stamp read fails
- **WHEN** the running jar's stamp read fails with an error other than the file being gone
- **THEN** no banner shows and the watch tries again next minute
