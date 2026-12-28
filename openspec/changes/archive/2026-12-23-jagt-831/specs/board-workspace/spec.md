## MODIFIED Requirements
### Requirement: A task is one row
Each task SHALL be one row of at most two lines: alias, title, badge (none while paused) and the one verb the server marks `onRow`;
then the status with its age and the checks dot. A row whose poll stopped rings its status.
A flagged task's alias chip SHALL carry the card's filled flag mark.
A task of parts SHALL stay one row; its hover lists each part with its repository and state.
A part asking the human SHALL show NEEDS INPUT naming its id.
#### Scenario: A title too long for its row
- **WHEN** a1's title is wider than its row, with or without a badge
- **THEN** the badge ends in `…` first, and only then the title; hovering a clipped one shows it whole, and one that fits shows no tip
#### Scenario: A poll stops on a closed task
- **WHEN** a1's poll stops while a2 is open **THEN** a1's row rings its status
#### Scenario: A task is flagged
- **WHEN** a task is flagged **THEN** its row leads its group and its alias chip shows the filled flag mark, bare once cleared
#### Scenario: A task of parts
- **WHEN** ABC-42 has `p1` running and `p2` asking **THEN** one row shows, its hover lists both, and its line reads NEEDS INPUT naming `p2`
#### Scenario: A paused task
- **WHEN** a task is paused **THEN** its row shows no badge and `‖ paused` with its age once; hovering the status holds the hint
#### Scenario: Focus from the list
- **WHEN** the human presses the row verb of a closed task **THEN** Focus runs on it and the pane keeps the task it had
