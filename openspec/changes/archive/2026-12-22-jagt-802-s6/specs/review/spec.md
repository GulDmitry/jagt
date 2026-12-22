## REMOVED Requirements

### Requirement: An unknown id digests the brief
**Reason**: A digest of the brief stood in for an id the host did not give; an unread id is read again.
**Migration**: See "An unread round id is read again".

## ADDED Requirements

### Requirement: An unread round id is read again
A round with any id unread SHALL refuse the sweep as unreadable, naming the cause, and the next sweep SHALL read it again;
no digest of the brief or a failing line stands in for an id. A red round whose failing job the host does not name SHALL be
unread. A command host with no `notesCommand` SHALL read every round as unread. A round the host names whole, with no id to
tell it by, SHALL relay on every sweep. The head commit SHALL be part of a red round's key and no part of a green one's.
#### Scenario: An id the host could not give
- **WHEN** the host's round ids are unread, or the checks are red and no failing job is named
- **THEN** the sweep answers unreadable and relays nothing, and the next sweep reads again
#### Scenario: A command host with no notes command
- **WHEN** a command host sets no `notesCommand`
- **THEN** its round is unread, never a whole round naming nothing
#### Scenario: A new commit, the same failing job
- **WHEN** ABC-42's checks stay red on job 9 and a new commit is pushed
- **THEN** the round is a new one and relays; the same commit and job relay once
#### Scenario: A new commit, green checks
- **WHEN** a push leaves the threads and their newest notes as they were and the checks are green
- **THEN** the round is the same and does not relay again
