## ADDED Requirements

### Requirement: The message line stands under a question
While the open task needs input, the one message line SHALL stand directly under the question, not at the pane's foot.
It SHALL hold the focus when the task opens.
Each option the session wrote in `task_notes.md` (`option: <answer> — <cost>`, the pick on `pick:`) SHALL be a chip there, the pick marked.
A chip fills the line and never sends it.
A full commit sha in the question SHALL show its first nine characters, its hover the whole.
#### Scenario: The message line stands under the question
- **WHEN** ABC-42 needs input **THEN** the message line stands directly under the question and holds the focus
- **AND** the pane's foot holds no second message line
#### Scenario: Options stand as chips under the question
- **WHEN** the session wrote the options 3 and 5 and picked 5 **THEN** two chips stand under the question, 5 marked
- **WHEN** the human presses the chip 3 **THEN** 3 stands in the message line and nothing is sent
- **WHEN** the session wrote no option **THEN** no chip stands
#### Scenario: A commit sha shows nine characters
- **WHEN** the question names a full commit sha **THEN** its first nine characters show and the hover holds it whole
