## MODIFIED Requirements

### Requirement: A port read answers a Reading
A port method reading an outside source SHALL answer a `Reading`: `Read` holding the fact, `Unreadable` with its cause, `Refused` naming
the seam whose credential the source rejected, or `Gone` where the source holds nothing. No caller SHALL map an `Unreadable` or `Refused`
reading to true, false or empty. A port read answering an `Optional`, a boolean, a collection or an `Answer` is counted by `port-reads-typed`,
which only falls.
#### Scenario: A session record that cannot be read
- **WHEN** the session record cannot be read while jagt asks whether a human's exchange is open
- **THEN** the transcript answers `Unreadable` and the window is not held for a human
#### Scenario: A session with no record
- **WHEN** the session kept no record **THEN** the transcript answers `Gone`, never an open or a closed exchange
#### Scenario: A port read answers untyped
- **WHEN** a port method outside the listed non-reads returns an `Optional`, a boolean, a collection or an `Answer`
- **THEN** `port-reads-typed` counts it, and the count only falls
#### Scenario: A code host read the host refused
- **WHEN** the host rejects the CLI's credential while jagt reads the resolved notes of a request
- **THEN** the code host answers `Refused` naming the CLI, and no note counts as resolved
#### Scenario: A code host jagt could not reach
- **WHEN** the CLI is missing or the host does not answer while jagt reads the pipeline on a deploy commit or the failed jobs of a pipeline
- **THEN** the code host answers `Unreadable` with `UNREACHED`, which counts toward no stop, while a read that reached the host and failed is `Unreadable` with `FAILED`
