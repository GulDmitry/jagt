## MODIFIED Requirements

### Requirement: A round is its host ids
A round SHALL be `RoundIds`, an observation `CodeHost.roundIds` reads from the host driver, never from the model or the
brief's wording: the id of each open thread with its newest note, the head commit, the failing job ids and its coverage.
A round with a thread, a page or a job unread SHALL be unread with its cause, never keyed. A round equal to the last
answered SHALL NOT relay again unless the task reported `PLAN_PENDING` since. A `lift` SHALL forget them.

#### Scenario: A ship between two equal reads
- **WHEN** ABC-42 ships and the next poll reads the same ids as the round before
- **THEN** the sweep says the round is unchanged and no fresh session starts

#### Scenario: Other words, same ids
- **WHEN** a reviewer's concession is copied differently, or the model writes other note ids, and the host gives the same
- **THEN** only the first poll relays

#### Scenario: A page the read did not hold
- **WHEN** the host holds more discussions than the pages read, or the read fails
- **THEN** the round is unread, naming the cause

#### Scenario: A host naming no head commit
- **WHEN** a command host names note ids and no head commit or job
- **THEN** the round is read from those ids, its head and jobs absent

#### Scenario: A round relayed after a hand-back
- **WHEN** a round is relayed after a hand-back to a session alive and idle within its cache lifetime
- **THEN** it is typed into that session, no fresh start; gone, past its context limit or cache lifetime, a fresh session starts
