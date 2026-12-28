## MODIFIED Requirements

### Requirement: A saved setting leaves the dialog as it was
The `jagt.yml` settings dialog SHALL keep its size and every field's position while a setting is saved: the restart footer holds its
height when empty. A row's hint always takes one line: `default` while `jagt.yml` leaves the key out, `set` once it has a value.
The row's hint repaints when a save succeeds.
An unset field shows the default the server sends as its placeholder.
A choice has no default: where `jagt.yml` leaves it out, no option is checked and its hint reads `required`.
#### Scenario: A restart-bound setting is saved
- **WHEN** the human changes a setting that needs a restart
- **THEN** the dialog's size and every field's position stay the same
- **AND** the row's hint reads `set`
#### Scenario: A required choice is unset
- **WHEN** `jagt.yml` leaves `tracker.mode` out
- **THEN** no option of its choice is checked and its hint reads `required`
