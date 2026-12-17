## MODIFIED Requirements

### Requirement: The brief is a file you may copy
What jagt tells a session at a step SHALL be its facts, then its `## <step>` section of `roles/session/brief.md`, copied from `.dist`; a section
the copy lacks SHALL be read from the `.dist`; an empty one leaves the facts alone (`StepRelay`); `## <step> +` adds its lines to the shipped one.

#### Scenario: Nothing copied
- **WHEN** no `roles/session/brief.md` exists **THEN** every step says what `roles/session/brief.md.dist` says

#### Scenario: A step left empty
- **WHEN** your copy holds `## plan` with nothing under it **THEN** an approved plan's session hears who read it and that it holds, and no more

#### Scenario: A step appended to
- **WHEN** your copy holds `## deploy +` with a line under it **THEN** the `deploy` step holds the shipped step, then that line

#### Scenario: A session starts
- **WHEN** a task's session is briefed **THEN** it reads the task's facts, then the `context` step, then jagt's `<hard_safety>` for this task
- **AND** its task line holds the board link `http://localhost:8290/?task=ABC-42`, on the public URL when one is set

#### Scenario: A copy that drops the safety rule
- **WHEN** your copy's `context` step says nothing of pushing **THEN** `<hard_safety>` still names the one branch the session may push

