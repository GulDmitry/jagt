## MODIFIED Requirements
### Requirement: Commands are two declarations
A verb a task owns SHALL be a `flow/capability/TaskAction` row gated by `Move`, run by `CommandService`; one no task owns is a
`command/GlobalCommand` bean
(`command/*`, collected by `GlobalCommands`) running itself. It declares the board part it opens typed alone and its tab (`offeredOn`).
`CommandReference` renders `help` and the palette's verb list. A launch creating no task is refused.
#### Scenario: Reports
- **WHEN** the human runs `stats`, `master` or `finished`
- **THEN** `stats` splits each open task's time: human, agent, host
- **AND** `stats` counts per task the moves a human made, `BY YOU`
- **AND** `stats` adds a `COLD` column, starts that read no cache as `3/40`, `?` where usage has no cache field
- **AND** `stats` ends with delivery over finished tasks: median and p85 per stage (`taken`, `request`, `approved`, `deployed`, `done`)
- **AND** it adds the share approved at first review, the share of rounds ending in a deploy, and stops by reason, each counted when set
- **AND** `master` the Master's verdicts the human overrode: passed then reverted or never deployed, failed then deployed
- **AND** `finished` every retired task with its status log, their median, the same split
