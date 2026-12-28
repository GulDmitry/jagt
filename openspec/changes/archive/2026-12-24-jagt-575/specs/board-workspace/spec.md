## MODIFIED Requirements
### Requirement: Rows keep their place
Rows SHALL keep their order inside their project group, each project by name; only `order: alias` lets a new task take a retired one's place.
The filter box (`/`) matches alias, ticket number or title, and the token `is:mine` keeps the tasks waiting on the human; `Esc` clears.
The verb `shelve` toggles a server-kept flag; a shelved task SHALL leave its group for the closed `shelf N` at the list's end, open while selected.
#### Scenario: A task turns to the human
- **WHEN** a task's checks fail while another's agent works **THEN** its row stays in its project group at its place and wears its attention mark
#### Scenario: Projects by name
- **WHEN** `jagt.yml` lists `beta` before `alpha` **THEN** the list and the launch boxes show `alpha` first; ticking both still sends `beta,alpha`
#### Scenario: The waiting count filters
- **WHEN** the human presses the header's waiting count
- **THEN** the filter box holds `is:mine` and only the cards waiting on the human show, under their project headings
- **WHEN** the human presses clear filters while `is:mine` and a phase are on **THEN** both clear and the list shows every task
#### Scenario: A task is shelved and taken back
- **WHEN** the human shelves a1 **THEN** its row leaves its group for `shelf 1`, closed until a click, in every browser and for the Master
- **WHEN** the human takes a1 back **THEN** its row returns to its own group at its place. Only the take-back and its end move it
#### Scenario: A shelved task gets news
- **WHEN** a shelved a1's checks fail **THEN** the shelf header wears a1's attention mark and a1 stays shelved
### Requirement: A task is one row
Each task SHALL be one row of at most two lines: alias, title, badge and the one verb marked `onRow`;
then the status with its age and the checks dot. A row whose poll stopped rings its status.
A flagged task's alias chip SHALL carry the filled flag mark.
A task of parts SHALL stay one row; its hover lists each part's repository and state, and a part asking shows NEEDS INPUT naming its id.
A working agent's last screen line SHALL end the second line, muted, whole in the hover.
#### Scenario: A row shows what its agent does
- **WHEN** a1's agent works **THEN** its second line ends in the session's last screen line, muted, whole in the hover; it goes once the agent stops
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
- **WHEN** the human presses the row verb of a task not open **THEN** Focus runs on it and the pane keeps the task it had

### Requirement: A change while closed is bold
A row whose status moved since the human last had it open SHALL show its title bold until it is opened. What was seen is kept in this
browser alone; a task met for the first time counts as seen.
#### Scenario: A round comes back
- **WHEN** a2's status moves while a1 is open **THEN** a2's title is bold, and picking a2 clears it
