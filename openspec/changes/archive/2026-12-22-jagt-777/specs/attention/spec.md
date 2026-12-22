## MODIFIED Requirements

### Requirement: A question is reported first
An agent MUST write its question, options and pick in `task_notes.md`, report `outcome=question` and end its turn (`context` rule 1); settings deny
the CLI dialog. One at CI_POLLING SHALL be refused, naming REVIEW_PENDING. `AgentReport.QUESTION` SHALL make `Move.owner` whoever `Turns.next` names,
any status, and the `DashboardLine` NEEDS INPUT. `YourMoveJob` SHALL ping once the projection turns a task YOU, or changes its advice while YOU,
report or not, after 5s; not one already yours.
#### Scenario: An agent stops to ask, a step the Master may not take
- **WHEN** an agent asks **THEN** NEEDS INPUT, one desktop ping the first time
- **AND** where the Master answers it in `act`, the card shows the Master at work and nobody is pinged until it gives up
- **WHEN** the task breaks a code guarantee **THEN** the agent asks before the code picks a side; "the ticket wins" is yours
- **WHEN** a session would ask with the CLI's question dialog, or ABC-42 stands at CI_POLLING and reports `outcome=question`
- **THEN** it is refused: the dialog, with question, options and pick in `task_notes.md` before the report; CI_POLLING, naming REVIEW_PENDING
- **WHEN** you `focus <task>` **THEN** an `OPEN QUESTIONS:` line ends its output
- **WHEN** its verdict leaves a plan or a round for you (`mine` names it) **THEN** you are pinged once
- **AND** a step the Master presses within five seconds pings nobody, as does a plan it returns with findings
- **WHEN** the Master gave a question up and the session's next turn ends **THEN** the note says the move is the human's
