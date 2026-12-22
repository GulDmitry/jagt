## MODIFIED Requirements

### Requirement: A round is its host ids
A round SHALL be `RoundIds`, an observation `CodeHost.roundIds` reads from the host driver, never from the model or the
brief's wording: the id of each open thread with its newest note, the head commit, the failing job ids and its coverage.
A round with a thread, a page or a job unread SHALL be unread with its cause, never keyed. A round equal to the last
answered SHALL NOT relay again unless the task reported `PLAN_PENDING` since. A `lift` SHALL forget them.
#### Scenario: A ship between two equal reads
- **WHEN** ABC-42 ships and the next poll reads the same ids as the round before **THEN** the round is unchanged, no fresh session starts
#### Scenario: Other words, same ids
- **WHEN** a concession is copied differently, or the model writes other note ids, and the host gives the same **THEN** only the first poll relays
#### Scenario: A page the read did not hold
- **WHEN** the host holds more discussions than the pages read, or the read fails **THEN** the round is unread, naming the cause
#### Scenario: A host naming no head commit
- **WHEN** a command host names note ids, no head, no job **THEN** the round is read from those ids alone
#### Scenario: A round relayed after a hand-back
- **WHEN** a round is relayed after a hand-back to a session alive and idle within its cache lifetime
- **THEN** it is typed into that session, no fresh start; gone, past its context limit or cache lifetime, a fresh session starts

### Requirement: An unread round id is read again
A round with any id unread SHALL refuse the sweep as unreadable, naming the cause, and the next sweep SHALL read it again.
No digest of the brief or a failing line stands in for an id. A red round whose failing job the host does not name SHALL be unread.
A command host with no `notesCommand` SHALL read every round as unread. A round the host names whole, with no id to tell it by,
SHALL relay on every sweep. The head commit SHALL be part of a red round's key and no part of a green one's.
#### Scenario: An id the host could not give
- **WHEN** a round id is unread, or red checks name no failing job **THEN** the sweep is unreadable and reads again
#### Scenario: A command host with no notes command
- **WHEN** a command host sets no `notesCommand` **THEN** its round is unread, never a whole round naming nothing
#### Scenario: A new commit, the same failing job
- **WHEN** ABC-42's checks stay red on job 9 and a new commit is pushed **THEN** the round is a new one and relays; the same commit relays once
#### Scenario: A new commit, green checks
- **WHEN** a push leaves green checks, the threads and their newest notes as they were **THEN** the round is the same and does not relay
