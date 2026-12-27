## MODIFIED Requirements

### Requirement: A model channel that cannot run refuses startup
A channel with an unreadable `prompt` SHALL refuse startup; one report names every problem.
So SHALL one whose `timeout` is no duration above zero or whose `tools` entry its run cannot load: the servers
`assistant.mcpConfig` pins for a channel delivery, else the agent CLI's list; servers that cannot be read make no entry unknown.
#### Scenario: A channel cannot run
- **WHEN** a `model` channel's prompt is no file beside `jagt.yml`, its `timeout` is `soon`, and `tools` names a server the agent CLI does not list
- **THEN** startup refuses with one report naming `prompt`, `timeout` and `tools`
#### Scenario: A pinned server is checked as pinned
- **WHEN** `assistant.mcpConfig` pins `browser`, the CLI lacks it and a channel lists it **THEN** it starts; pinning `wiki` alone refuses it

### Requirement: A board verb sends a test point to one channel
The global verb `notify <channel>` SHALL send one test point to the channel the human names: `test` true, empty placeholders, one attempt,
never recorded in `ToldOnce.points`, each with its own `deliveryKey`.
Its answer shows as the verb's result with the reason of a `skipped` or `failed` one; only `delivered` ends the channel's mark.
It replaces nothing on a card: no task owns it. It is listed only while a channel is configured. The Master never presses it.
#### Scenario: A test to a marked channel
- **WHEN** `chat` is marked and the human sends it a test that answers `delivered` **THEN** the mark ends and no point is recorded as told
#### Scenario: A test fails
- **WHEN** the test answers `failed` or `skipped`
- **THEN** the verb shows its reason; marks and ledger stay as they were
#### Scenario: A test send has its own key
- **WHEN** the human sends two tests to `chat` **THEN** their `deliveryKey` values differ, so the second is not skipped for finding the first
