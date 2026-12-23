## MODIFIED Requirements
### Requirement: A task is one row
Each task SHALL be one row of at most two lines: alias, title, badge (none while paused) and the one verb the server marks `onRow`;
then the status with its age and the checks dot. A row whose poll stopped rings its status.
A flagged task's alias chip SHALL carry the card's filled flag mark.
#### Scenario: A title too long for its row
- **WHEN** a1's title is wider than its row, with or without a badge
- **THEN** the badge ends in `…` first, and only then the title; hovering a clipped one shows it whole, and one that fits shows no tip
#### Scenario: A poll stops on a closed task
- **WHEN** a1's poll stops while a2 is open **THEN** a1's row rings its status
#### Scenario: A task is flagged
- **WHEN** a task is flagged
- **THEN** its row leads its group
- **AND** its alias chip shows the filled flag mark; a cleared flag leaves the chip bare
#### Scenario: A paused task
- **WHEN** a task is paused **THEN** its row shows no badge and `‖ paused` with its age once; hovering the status holds the hint
#### Scenario: Focus from the list
- **WHEN** the human presses the row verb of a task not open **THEN** Focus runs on it and the pane keeps the task it had

## RENAMED Requirements
- FROM: `### Requirement: A task's refused Master reads are in its title's hover`
- TO: `### Requirement: A task's Master facts are in its title's hover`

## MODIFIED Requirements
### Requirement: A task's Master facts are in its title's hover
The card's title hover SHALL read `Master reads refused: N` once the read gate refused a Master call for the task.
It SHALL read `You keep: …` and `Master holds: …` for the plan rights; both replace the unseen warning: no mark, control or legend row.
#### Scenario: Reads were refused
- **WHEN** the read gate refused 3 Master calls for ABC-42; **THEN** its title's hover reads `Master reads refused: 3`
- **WHEN** none was refused; **THEN** the hover has no such line
#### Scenario: A card names the rights you keep
- **WHEN** `mine` keeps `plan`, `replan` and ABC-42 has `replan` handed **THEN** its hover reads `You keep: plan` and `Master holds: replan`
