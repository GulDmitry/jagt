## MODIFIED Requirements
### Requirement: Rows keep their place
Rows SHALL keep their order inside their project group, each project by name; only `order: alias` lets a new task take a retired one's place.
The filter box (`/`) matches alias, ticket number or title, and the token `is:mine` keeps the tasks waiting on the human; `Esc` clears.

#### Scenario: A task turns to the human
- **WHEN** a task's checks fail while another task's agent works
- **THEN** its row stays in its project group at its place and wears its attention mark

#### Scenario: Projects by name
- **WHEN** `jagt.yml` lists `beta` before `alpha`
- **THEN** the task list and the launch boxes show `alpha` first; ticking both still sends `beta,alpha`

#### Scenario: The waiting count filters
- **WHEN** the human presses the header's waiting count
- **THEN** the filter box holds `is:mine` and only the cards waiting on the human show, under their project headings
- **WHEN** the human presses clear filters while `is:mine` and a phase are on
- **THEN** both clear and the list shows every task

### Requirement: A task is one row
Each task SHALL be one row of at most two lines: alias, title, badge and the one verb the server marks `onRow`; then the status with its age
and the checks dot. A row whose poll stopped rings its status.
A flagged task's alias chip SHALL carry the card's filled flag mark.

#### Scenario: A title too long for its row
- **WHEN** a1's title is wider than its row
- **THEN** the row ends it in `…`, and hovering the title shows it whole; a title that fits shows no tip

#### Scenario: A poll stops on a closed task
- **WHEN** a1's poll stops while a2 is open
- **THEN** a1's row rings its status

#### Scenario: A task is flagged
- **WHEN** a task is flagged
- **THEN** its row leads its group
- **AND** its alias chip shows the filled flag mark; a cleared flag leaves the chip bare

#### Scenario: Focus from the list
- **WHEN** the human presses the row verb of a task that is not open
- **THEN** Focus runs on that task and the pane keeps the task it had
