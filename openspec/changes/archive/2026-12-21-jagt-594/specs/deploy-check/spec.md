## MODIFIED Requirements

### Requirement: A deploy waits on a reach jagt lost
A read jagt could not make at all SHALL keep the deploy open as `waiting on its pipeline`. Such a read is a CLI missing, signed out or refused, a
credential the host or the project's command rejected, or a host unreachable. It counts toward no stop and resets no count. That is jagt's lost
reach: held per driver and host in memory, ended by the next read through that pair that succeeds. A retry waiting for its time stays armed.

#### Scenario: The CLI is signed out
- **WHEN** `glab` is signed out for three reads running
- **THEN** ABC-42 stays deployed, its line says `waiting on its pipeline`, and the header carries the lost reach
- **AND** once the human signs in, the next tick's read lists the pipeline and clears the lost reach

#### Scenario: A rejected token
- **WHEN** the host's CLI or the project's pipeline command answers that its token expired or was revoked
- **THEN** ABC-42 stays deployed and the header carries the lost reach, naming the environment variable the token came from where there is one
