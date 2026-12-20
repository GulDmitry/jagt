## MODIFIED Requirements

### Requirement: A settled decision holds across rounds
`master-decisions.md` SHALL hold what earlier rounds settled; a read SHALL quote every list capped, with its total or folded count.
#### Scenario: An earlier round settled something
- **WHEN** a later reviewer meets it **THEN** only a blocking reason reopens it
- **WHEN** a list passes its cap **THEN** the quote keeps the newest 40 decisions, 50 prompts, the head of notes and plan, 20 repositories
