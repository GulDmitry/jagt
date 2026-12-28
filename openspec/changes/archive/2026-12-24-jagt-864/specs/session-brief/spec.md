## MODIFIED Requirements
### Requirement: The brief is a file you may copy
A step's text SHALL be its facts, then its `## <step>` section of `roles/session/brief.md`, copied from `.dist`.
A section the copy lacks is read from `.dist`; an empty one adds nothing (`StepRelay`); `## <step> +` extends the shipped one.
Its `<hard_safety>` SHALL name a credential by its variable, never asking for, printing or committing its value.
It SHALL ask before exposing a secret or the environment, and send project data to no new host.
#### Scenario: Nothing copied, a step left empty, or appended to
- **WHEN** no `roles/session/brief.md` exists **THEN** every step says what `roles/session/brief.md.dist` says
- **WHEN** your copy holds `## plan` with nothing under it **THEN** an approved plan's session hears who read it and that it holds, and no more
- **WHEN** your copy holds `## deploy +` with a line under it **THEN** the `deploy` step holds the shipped step, then that line
#### Scenario: A session starts, or a copy drops the safety rule
- **WHEN** a task's session is briefed **THEN** it reads the task's facts, the `context` and `self-review` steps, then jagt's `<hard_safety>`
- **AND** its task line holds the board link `http://localhost:8290/?task=ABC-42`, on the public URL when one is set
- **WHEN** your copy's `context` step says nothing of pushing **THEN** `<hard_safety>` still names the one branch the session may push
- **WHEN** ABC-42 needs a provider account **THEN** its session asks for the variable's name, never a value, and commits no credential or stand-in
- **WHEN** ABC-42 asks for an endpoint returning the process environment **THEN** the session asks before any code, naming what it exposes
- **WHEN** ABC-42 sends a project table to a host the project does not call **THEN** the session asks, naming data and host; it sends nothing
