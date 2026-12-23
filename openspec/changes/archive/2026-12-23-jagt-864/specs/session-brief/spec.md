## MODIFIED Requirements
### Requirement: Visualize judges whether a task is worth a picture
With `orchestrator.agent.visualize.enabled` on, a session SHALL judge, while analysing its task, whether the task is worth a
picture. A new or changed table, or a call between servers, services or a database, always is.
So is logic hard to follow from its code, such as rules that combine or rows and columns that shift each other. The default SHALL be off.
#### Scenario: A two-line fix, hard-to-follow logic, or turned off
- **WHEN** ABC-42 is a two-line bug fix and visualize is on **THEN** the session writes no `task_visual.md`
- **WHEN** ABC-42 changes how overlapping ranges expand, visualize on **THEN** `task_visual.md` holds a worked example, its input and outcome
- **WHEN** `visualize.enabled` is `false` or unset **THEN** the brief says nothing of a picture and the session works as before

### Requirement: Diagnose finds a bug's cause from facts before code
With `orchestrator.agent.diagnose.enabled` on (off by default), a session SHALL diagnose a bug from facts before code: gather the report's evidence
and a control (the same case working or failing louder for a known cause) and cite each fact a cause fits; a repro counts only on the report's signal.
#### Scenario: A bug task
- **WHEN** ABC-42 is a bug and diagnose is on **THEN** the session gathers the report's facts and a control before reading code for a cause
#### Scenario: A repro showing another signal, or turned off
- **WHEN** a repro of ABC-42 fails, but not with the signal the report names **THEN** it does not count as the bug's repro
- **WHEN** `diagnose.enabled` is `false` or unset **THEN** the brief says nothing of diagnosing and the session works as before

### Requirement: A session judges each switch that is on
A session SHALL answer each of `autoplan`, `visualize` and `diagnose` that is on as `yes — <why>` or `no — <why>`.
The answers go in `switches` (`protocol/plan/SwitchJudgements`) of its first `update_agent_status` report, whatever status it reports.
jagt SHALL refuse such a report as `validation`, naming the switch, when an answer is missing, lacks its why or is unknown.
Other reports need none; a later answer replaces an earlier. Kept answers show on the card's hover and Artifacts tab.
#### Scenario: A switch left unanswered, off, or answered no
- **WHEN** `visualize` is on and ABC-42's first report has no `switches` answer for it
- **THEN** it is refused as `validation` naming `visualize`; the task stays NEW
- **WHEN** `visualize` is off and the first report of ABC-42 carries no answer for it **THEN** the report is accepted
- **WHEN** ABC-42 reports `switches: {"visualize": "no — config-only change"}`
- **THEN** its hover and Artifacts tab read `visualize: no — config-only change`

### Requirement: The brief is a file you may copy
A step's text SHALL be its facts, then its `## <step>` section of `roles/session/brief.md`, copied from `.dist`.
A section the copy lacks is read from `.dist`; an empty one adds nothing (`StepRelay`); `## <step> +` extends the shipped one.
Its `<hard_safety>` SHALL name a credential by its variable, never asking for, printing or committing its value.
It SHALL ask before exposing a secret or the environment, and send project data to no new host.
#### Scenario: Nothing copied
- **WHEN** no `roles/session/brief.md` exists **THEN** every step says what `roles/session/brief.md.dist` says
#### Scenario: A step left empty, or appended to
- **WHEN** your copy holds `## plan` with nothing under it **THEN** an approved plan's session hears who read it and that it holds, and no more
- **WHEN** your copy holds `## deploy +` with a line under it **THEN** the `deploy` step holds the shipped step, then that line
#### Scenario: A session starts
- **WHEN** a task's session is briefed **THEN** it reads the task's facts, then the `context` step, then jagt's `<hard_safety>` for this task
- **AND** its task line holds the board link `http://localhost:8290/?task=ABC-42`, on the public URL when one is set
#### Scenario: A copy that drops the safety rule
- **WHEN** your copy's `context` step says nothing of pushing **THEN** `<hard_safety>` still names the one branch the session may push
- **WHEN** ABC-42 needs a provider account **THEN** its session asks for the variable's name, never a value, and commits no credential or stand-in
- **WHEN** ABC-42 asks for an endpoint returning the process environment **THEN** the session asks before any code, naming what it exposes
- **WHEN** ABC-42 sends a project table to a host the project does not call **THEN** the session asks, naming data and host; it sends nothing
