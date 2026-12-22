## MODIFIED Requirements

### Requirement: A driver tells its host's words in jagt's five
Each driver SHALL tell what its host says of a pipeline in five words: `success`, `failed`, `running`, `none`, `unknown`. It SHALL tell each failed
job as infrastructure or code. No host's wording passes it. A job the host calls a script failure SHALL be infrastructure when its trace shows it
ended before its script step ran.

#### Scenario: A cancelled run, and one that never started
- **WHEN** the host says a run was cancelled, or a run's conclusion is `startup_failure`
- **THEN** the driver tells the first `failed`, and the failed job of the second as infrastructure

#### Scenario: A job dead before its script ran
- **WHEN** a job says `script_failure` and its trace ends in `get_sources`, and another says it and its trace ends in `step_script`
- **THEN** the driver tells the first as infrastructure and the second as code
