## MODIFIED Requirements

### Requirement: A headless run has a spend ceiling
Every headless run SHALL be held to `orchestrator.assistant.maxCostUsd`, 2.55 unless set, and to the turns `maxTurnsByKind`
gives its kind: 8 for REVIEW_SWEEP, none for the others. A run reaching either SHALL come back as a failure.

#### Scenario: A run under the ceiling
- **WHEN** a headless read costs less than `maxCostUsd` **THEN** it answers as before

#### Scenario: A run reaches the ceiling
- **WHEN** a headless read reaches `maxCostUsd` before it answers **THEN** it fails naming the spend ceiling, with no answer read

#### Scenario: A review sweep reaches its turn cap
- **WHEN** a REVIEW_SWEEP read takes more than 8 turns **THEN** the CLI stops it and it fails as any failed read does
