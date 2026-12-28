## ADDED Requirements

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
