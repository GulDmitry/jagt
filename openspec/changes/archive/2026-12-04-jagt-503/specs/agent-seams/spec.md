## ADDED Requirements

### Requirement: A keyed OpenCode endpoint is reached with its key
`orchestrator.opencode.apiKeyEnv` SHALL name the environment variable holding the endpoint's key, never the key. Set, the
OpenCode provider's `apiKey` SHALL reference that variable, so no file holds the key. The endpoint's `/models` read
SHALL send its value as a bearer token. Blank, the default, the endpoint SHALL be reached keyless.

#### Scenario: A keyed endpoint
- **WHEN** `apiKeyEnv` is `ABC_KEY` and `ABC_KEY` holds `k-42`
- **THEN** the session's and every read's OpenCode config names `{env:ABC_KEY}` as the provider's `apiKey`
- **AND** the endpoint's `/models` read carries `Authorization: Bearer k-42`

#### Scenario: A keyless endpoint
- **WHEN** `apiKeyEnv` is blank
- **THEN** the provider has no `apiKey` and the `/models` read carries no `Authorization`
