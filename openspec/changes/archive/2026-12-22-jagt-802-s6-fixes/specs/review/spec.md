## MODIFIED Requirements

### Requirement: An unread round id is read again
A round with any id unread SHALL refuse the sweep as unreadable, naming the cause; the next sweep SHALL read it again.
No digest or failing line stands in for an id. A red round whose failing job the host does not name SHALL be unread.
A command host with no `notesCommand` SHALL read every round as unread. A round naming nothing SHALL relay on every sweep.
The head commit SHALL key every round. The third unread read in a row SHALL ask the human once, naming cause and fix.
#### Scenario: An id the host could not give
- **WHEN** a round id is unread, or red checks name no failing job **THEN** the sweep is unreadable and reads again
#### Scenario: A command host with no notes command
- **WHEN** a command host sets no `notesCommand` **THEN** its round is unread, never a whole round naming nothing
#### Scenario: A new commit, the same failing job
- **WHEN** ABC-42's checks stay red on job 9 and a new commit is pushed **THEN** the round is a new one and relays; the same commit relays once
#### Scenario: A new commit, green checks
- **WHEN** a push leaves green checks, or the host names only the head **THEN** a new head relays the round; the same head does not
#### Scenario: Unread three times running
- **WHEN** ABC-42's round is unread on a third sweep in a row **THEN** one question names the cause and its fix; a readable round ends the run
