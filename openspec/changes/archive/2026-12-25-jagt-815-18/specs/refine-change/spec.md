## ADDED Requirements

### Requirement: A skill or a brief is a model's change written as text
A model SHALL write the change for the homes `skill` and `brief` as text, with no tool, from the role's brief and the class's items.
The role SHALL write its files only under the paths of the home's `homes` row.
The role SHALL run no replay and ask for no test name.
Design: [`roles/refine/design.md`](../../../roles/refine/design.md).

#### Scenario: A skill or a brief is kept unreplayed
- **WHEN** the model writes files under the paths of a `skill` or `brief` home **THEN** the change is kept with the replay line `none`
- **AND** no replay command, no commit and no test name is needed
- **AND** a file outside the paths makes the change unproven

### Requirement: A skill or a brief is proven by eval cases
The role's cases under `roles/refine/eval` SHALL name a home, its paths, the items, and the path and text the change expects.

#### Scenario: A skill or a brief is proven by eval cases
- **WHEN** an answer has a cause, files only under the paths and one file the case matches **THEN** the case holds
- **AND** an answer lacking any of the three fails it, naming each problem
