## MODIFIED Requirements

### Requirement: A session asks once per round and checks once per change
A session SHALL report a round's open questions in one `outcome=question`, after it has finished every slice the questions do not block.
It SHALL take a reversible choice inside the plan itself, naming it on `OPEN QUESTIONS:`, and answer every Master finding before it hands back.
It SHALL run a check once per change, the full checks once at a slice's end, and write a `Next:` line in `task_notes.md`.
#### Scenario: Asking
- **WHEN** a session meets three open questions in one round **THEN** it reports them in one `outcome=question`
- **WHEN** one question blocks slice 2 of ABC-42's three slices **THEN** it finishes slices 1 and 3, then asks
- **WHEN** a choice is reversible and inside the plan **THEN** the session takes it, names it on `OPEN QUESTIONS:` and does not ask
- **WHEN** the Master returns several findings of ABC-42's plan **THEN** the session answers them all before it hands back
