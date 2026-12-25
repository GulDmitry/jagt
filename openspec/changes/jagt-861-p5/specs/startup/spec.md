## ADDED Requirements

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
