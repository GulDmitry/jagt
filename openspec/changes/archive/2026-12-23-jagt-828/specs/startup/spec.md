## MODIFIED Requirements
### Requirement: A bad install is refused at once, offline
A start SHALL refuse a missing or wrong setup with **every** problem at once, each naming the key that fixes it; a
tool only tidying up after a task (`lsof`, `pkill`) missing is said once and starts anyway. It checks nothing over
the network; `--orchestrator.startup-checks=false` skips the checks about the machine, never those of jagt's own files.
A `claude.command` bare name not on PATH is refused: the headless reads start it whichever `agent.cli` runs the tasks.
#### Scenario: Missing or wrong setup
- **WHEN** something the setup needs is missing or wrong, such as an unknown `agent.cli` or a moved `agentDisabledPlugins`, and you start jagt
- **THEN** it is refused with every problem at once, each naming its key: an unknown `agent.cli` its value, a moved one its new place
#### Scenario: Wrong token or unreachable host
- **WHEN** a token is wrong or the host unreachable, and you start jagt
- **THEN** it is not detected: a start checks nothing over the network
#### Scenario: No desktop
- **WHEN** a suite boots on a machine with no desktop and you pass `--orchestrator.startup-checks=false`
- **THEN** every check of the machine is skipped
#### Scenario: Checks off, cases missing
- **WHEN** you start jagt with the checks off and no case file in its root
- **THEN** it is refused, naming the steps no case sends
#### Scenario: The board port is held
- **WHEN** another jagt or process listens on the board port, and you start jagt
- **THEN** it exits at once with one line naming the port, and logs no ERROR and no stack
#### Scenario: Linux with the platform unset
- **WHEN** you start jagt on Linux with the platform left unset **THEN** it starts with the Linux drivers
#### Scenario: A platform other than the machine's
- **WHEN** `platform` names an OS other than the one the machine reports, and you start jagt
- **THEN** it is refused, naming both

