## MODIFIED Requirements

### Requirement: A session spends few turns
The `context` rules SHALL tell a session that each call re-sends its whole context: independent reads go in one call, each a line range, and a red build's summary is read in the run's own call, every failure it names fixed before the next run.
#### Scenario: A build goes red
- **WHEN** ABC-42's build fails on three tests **THEN** the session reads their summary in that call and fixes all three before it reruns

### Requirement: A session asks once per round and checks once per change
A session SHALL report a round's open questions in one `outcome=question`, after it has finished every slice the questions do not block.
It SHALL take a reversible choice inside the plan itself, naming it on `OPEN QUESTIONS:`, and answer every Master finding before it hands back.
It SHALL run a check once per change, the full checks once at a slice's end, and write a `Next:` line in `task_notes.md`.
A human's answer picking none of the options it gave SHALL be asked again once, naming them, and applied as none; a second such answer is applied as the nearest option, named on `OPEN QUESTIONS:`.
#### Scenario: Asking
- **WHEN** a session meets three open questions in one round **THEN** it reports them in one `outcome=question`, after the slices they do not block
- **WHEN** a choice is reversible and inside the plan **THEN** the session takes it, names it on `OPEN QUESTIONS:` and does not ask
- **WHEN** the Master returns several findings of ABC-42's plan **THEN** the session answers them all before it hands back
- **WHEN** ABC-42's session asked which of two options and the human answers yes **THEN** it asks once more naming both options and applies neither
- **WHEN** that second answer picks neither **THEN** the session applies the nearest option and names it on `OPEN QUESTIONS:`
