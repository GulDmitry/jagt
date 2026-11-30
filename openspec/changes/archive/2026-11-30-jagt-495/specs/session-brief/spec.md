## ADDED Requirements

### Requirement: plan.md alone holds the whole task
A session's `plan.md` SHALL name every field, value and behaviour the change touches, a mapping as one `source -> target`
row each, and each `[here]` criterion SHALL say what it covers. `task_visual.md` MAY repeat it and SHALL NOT hold what the plan lacks.
The Master SHALL answer not ready, naming `task_visual.md`, for a plan whose content sits only there.

#### Scenario: A mapping between two systems
- **WHEN** ABC-42 maps fields between two systems and visualize is on
- **THEN** `plan.md` lists every mapped field as a `source -> target` row, and `task_visual.md` may draw them again

#### Scenario: A field list only in the picture
- **WHEN** the plan of ABC-42 says its field mapping is in `task_visual.md`
- **THEN** the Master answers not ready, naming `task_visual.md`
