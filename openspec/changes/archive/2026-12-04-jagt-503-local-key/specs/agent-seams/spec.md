## ADDED Requirements

### Requirement: A keyed local model endpoint is reached with its key
`orchestrator.assistant.local.apiKeyEnv` SHALL name the environment variable holding the local endpoint's key, never the
key. Set, every chat completion and the `/models` read SHALL send its value as a bearer token. Blank, the default, the
endpoint SHALL be reached keyless.

#### Scenario: A keyed local endpoint
- **WHEN** `assistant.local.apiKeyEnv` is `ABC_KEY` and `ABC_KEY` holds `k-42`
- **THEN** a read sent to the endpoint and its `/models` read carry `Authorization: Bearer k-42`

#### Scenario: A keyless local endpoint
- **WHEN** `assistant.local.apiKeyEnv` is blank
- **THEN** a read sent to the endpoint carries no `Authorization`
