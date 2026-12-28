## MODIFIED Requirements

### Requirement: A deploy pipeline red on infrastructure is retried
A pipeline red on infrastructure SHALL be retried and counted as a request's is, and stops the task as `INFRA` after the last retry.
A `command` project's `pipelineCommand` exiting 70 SHALL read as `failed` with every failed job on infrastructure.
#### Scenario: The deploy pipeline dies on infrastructure
- **WHEN** the pipeline on ABC-42's deploy commit went red with every failed job on infrastructure
- **THEN** the deploy stays open and its line names the retry **AND** after the last retry the task stops as `INFRA`
#### Scenario: A command pipeline dies on infrastructure
- **WHEN** `pipelineCommand` prints `failed` and exits 70 for ABC-42's deploy commit
- **THEN** the pipeline is retried once and the line shows retry 1/2
