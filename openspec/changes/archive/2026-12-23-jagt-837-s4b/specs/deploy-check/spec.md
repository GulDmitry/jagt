## ADDED Requirements

### Requirement: A command names its pipeline by the commit
The `command` driver SHALL name the pipeline it read by the commit's sha, blank where `pipelineCommand` printed `none`. `retryCommand` SHALL get that name as `{pipeline}`.

#### Scenario: A red pipeline is re-run
- **WHEN** `pipelineCommand` printed `failed` for commit `0123abc` and jagt re-runs it
- **THEN** `retryCommand` runs with `{pipeline}` set to `0123abc`
