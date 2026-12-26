## MODIFIED Requirements

### Requirement: A port read answers a Reading
A port method reading an outside source SHALL answer a `Reading`: `Read` holding the fact, `Unreadable` with its cause, `Refused` naming
the seam whose credential the source rejected, or `Gone` where the source holds nothing. No caller SHALL map an `Unreadable` or `Refused`
reading to true, false or empty. A port read answering an `Optional`, a boolean, a collection or an `Answer` is counted by `port-reads-typed`,
which only falls.
#### Scenario: A session record that cannot be read
- **WHEN** the session record or its directory cannot be read while jagt asks about an open exchange, the human's words or the log
- **THEN** the transcript answers `Unreadable`, never a closed exchange, an empty list or a missing log; the window is not held for a human
#### Scenario: A session with no record
- **WHEN** the session kept no record **THEN** the transcript answers `Gone`, never an open or a closed exchange
#### Scenario: A port read answers untyped
- **WHEN** a non-read port method returns an `Optional`, a boolean, a collection or an `Answer` **THEN** `port-reads-typed` counts it
#### Scenario: A code host read the host refused
- **WHEN** the host rejects the CLI's credential **THEN** the code host answers `Refused` naming the CLI, and no note counts as resolved
- **AND** a note read the host cannot answer is `Unreadable` carrying the host's sentence, never an empty list
#### Scenario: A code host jagt could not reach
- **WHEN** the host does not answer a pipeline read **THEN** it is `Unreadable`, `UNREACHED` or `FAILED`, and no stop counts it
#### Scenario: A release feed that errs
- **WHEN** the release feed answers a server error **THEN** the read is `Unreadable` and the reach mark names the feed
