## MODIFIED Requirements

### Requirement: The human's own word stands over the Master
Every read SHALL quote the human's own words to the session (`AgentRuntime.humanSaid`), messages queued mid-turn included,
overruling any decision taken for them ([0010](../../../docs/decisions/0010-the-humans-own-word-stands-over-the-master.md)).
A quote of theirs the read lacks SHALL be theirs to confirm, never a ground to decide.
#### Scenario: The human's words cannot be read
- **WHEN** reading them fails
- **THEN** the round stops
#### Scenario: The human types while the session works
- **WHEN** the human types "keep the remap" mid-turn **THEN** `humanSaid` and `read_transcript` carry it
#### Scenario: A session quotes words the read lacks
- **WHEN** a session quotes the human and `<human_said>` lacks the quote **THEN** the Master decides nothing and asks the human
