# config-keys Specification

## Purpose
Holds how a `jagt.yml` key is checked and carried: unknown, retired and renamed keys; read it before adding, renaming or retiring a key.

## Requirements

### Requirement: A renamed or retired key is carried in the local configuration
A change renaming or retiring a `jagt.yml` key SHALL carry the local `jagt.yml` to the new key in the same commit. The commit gate
SHALL refuse it while the harness check names an old key the local `jagt.yml` holds, with its new key.
#### Scenario: An old key left in the local file
- **WHEN** the local `jagt.yml` holds `viewer.tmuxSession` after the rename to `viewer.session`
- **THEN** the harness check fails naming `orchestrator.viewer.tmuxSession` and `orchestrator.viewer.session`

### Requirement: A key no record holds is refused at start
The start check SHALL refuse a key under `orchestrator` that no config record reads, in every section.
It names the key, the file and the nearest known key beside it.
The known keys SHALL come from `ConfigFile` and each `@ConfigurationProperties` record at its prefix.
A key below a map or a list of scalars SHALL be taken as written.
A written null is no key. A retired key is named once, by its own reason.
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
#### Scenario: A key an environment reader names
- **WHEN** `jagt.yml` writes `livePort`, which a placeholder reads and `LaunchProperties` declares
- **THEN** the start does not refuse it
#### Scenario: A key a class reads by hand and no record holds
- **WHEN** a main class reads a top-level `orchestrator` key that no record holds
- **THEN** `ConfigReferenceTest` fails naming it
#### Scenario: A retired key is named once
- **WHEN** `jagt.yml` writes `agent.model`
- **THEN** the start is refused once, naming `orchestrator.agent.model` and `orchestrator.agent.tiers`
#### Scenario: A renamed key
- **WHEN** `jagt.yml` writes `tmuxSocket`, renamed to `tmux.socket`
- **THEN** the start goes on and notes `orchestrator.tmuxSocket` once, with its new name

### Requirement: The local file check names an unknown key
The local file check SHALL name each unknown key of the local `jagt.yml` with its nearest known key, through the schema the start check uses.
It SHALL see every record of the assembly, name a retired key once, by its reason, and a renamed key by its new name only.
#### Scenario: A misspelt key in the local file
- **WHEN** the local `jagt.yml` writes `projects.demo.basebranch`
- **THEN** the check fails naming `orchestrator.projects.demo.basebranch` and `orchestrator.projects.demo.baseBranch`
#### Scenario: A renamed key in the local file
- **WHEN** the local `jagt.yml` writes `sessionHost`, renamed to `multiplexer`
- **THEN** the check names `orchestrator.sessionHost` and `orchestrator.multiplexer`, and no unknown key

### Requirement: A class reads its key through its record
A class needing the value of a `jagt.yml` key SHALL take the `@ConfigurationProperties` record declaring it by constructor injection.
Only a key Spring reads where no record exists yet (a condition, a placeholder, a start-time property) MAY be named by its reader;
its spelling SHALL equal its record component's bound name, and `ConfigReferenceTest` fails the build on a difference.
A default stays with the class reading the key.
#### Scenario: An address left unset follows the running port
- **WHEN** `mcpUrl`, `hookUrl` and `gateUrl` are unset and the backend runs on port 9111
- **THEN** each address is built on `127.0.0.1:9111`
#### Scenario: A written address wins
- **WHEN** `mcpUrl` is written and the backend runs on port 9111
- **THEN** the MCP endpoint answers the written address
#### Scenario: An unset release feed names the project releases and upgrades nothing
- **WHEN** `releaseFeed.url` and `releaseFeed.autoUpgrade` are unset
- **THEN** the feed reads the releases of the project and no kept release is switched to
#### Scenario: A replay without a recording is refused
- **WHEN** the agent CLI is `replay` and `replay.file` is unset
- **THEN** the backend refuses to start, naming `orchestrator.replay.file`
#### Scenario: An unset interaction log still records
- **WHEN** `interactionLog` is unset and the board reports a press
- **THEN** the press is written to the interaction log

### Requirement: An enum key takes only one of its constants
The start check SHALL refuse an enum key's value that is empty, null or no constant; it never binds it to a default.
It names the key and the constants. Case and the separators `-` and `_` do not count.
Every enum-typed key of `ConfigFile` and of each `@ConfigurationProperties` record SHALL be one the check reaches (`config-enum-strict`).
#### Scenario: An empty enum value
- **WHEN** `jagt.yml` writes `assistant.local.kinds: [""]` or `[~]`
- **THEN** the start is refused naming `orchestrator.assistant.local.kinds[0]`, `empty` and the constants
#### Scenario: An unknown enum value
- **WHEN** `jagt.yml` writes `assistant.local.kinds: [review-swep]`
- **THEN** the start is refused naming `orchestrator.assistant.local.kinds[0]`, `review-swep` and `review-sweep`
#### Scenario: An enum key the check cannot reach
- **WHEN** a record the check does not walk types a key as an enum **THEN** `config-enum-strict` fails naming the key
