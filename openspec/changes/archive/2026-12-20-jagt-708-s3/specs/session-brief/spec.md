## MODIFIED Requirements

### Requirement: A session asks once per round and checks once per change
#### Scenario: Three open questions in one round
- **WHEN** a session meets three open questions in one round **THEN** it reports them in one `outcome=question`
#### Scenario: A reversible choice inside the plan
- **WHEN** a choice is reversible and inside the plan **THEN** the session takes it, names it on `OPEN QUESTIONS:` and does not ask
#### Scenario: Several plan findings
- **WHEN** the Master returns several findings of ABC-42's plan **THEN** the session answers them all before it hands back
