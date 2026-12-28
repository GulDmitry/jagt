## MODIFIED Requirements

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
