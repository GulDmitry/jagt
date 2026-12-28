## MODIFIED Requirements

### Requirement: A decline is read back to acceptance
A session's `no_changes` reply to an `acceptance-round` SHALL be read back to acceptance once the session has replied:
acceptance accepts it, which ends the check `declined`, or disputes it with the evidence against it. A first dispute SHALL be a question on
the DEPLOYED card, the Master's in `act` unless you keep `answer`. A second dispute SHALL be yours alone where `mine` keeps `accept`,
else asked as the first. After it nothing is read for that deploy.

#### Scenario: Acceptance accepts the reason
- **WHEN** the session answers an `acceptance-round` with `no_changes` and acceptance finds no evidence against its reason
- **THEN** the check ends `declined` and the card keeps DEPLOYED with the reason in its hover

#### Scenario: Acceptance disputes once
- **WHEN** acceptance disputes the session's reason **THEN** the card asks the Master in `act`, else the human, and the session hears the answer

#### Scenario: Acceptance disputes again
- **WHEN** the session replies `no_changes` once more and acceptance disputes it again
- **THEN** with `mine: [accept]` the question waits for you alone, else as the first; acceptance reads nothing after it
