## ADDED Requirements

### Requirement: A task's withheld action is refused on every path
One `CapabilityInterceptor` per withholdable action SHALL refuse it ahead of its capability while the task withholds it.
The human's verb, the Master in `act`, `deploy.onApproval` and any job cross that one gate
([0285](../../../docs/decisions/0285-a-guarantee-has-one-gate.md)). The refusal is a sentence: nothing is written, the task is not stopped.
#### Scenario: Deploy is withheld
- **WHEN** the human withholds `deploy` on ABC-42
- **THEN** the human's `deploy`, the Master in `act` and `deploy.onApproval` are each refused for ABC-42
- **AND** ABC-43, which withholds nothing, deploys as before
#### Scenario: The action is released
- **WHEN** the human releases `deploy` on ABC-42 **THEN** the next `deploy` runs

### Requirement: A task keeps what it withholds
A task SHALL keep a set of withheld `TaskAction`s, empty by default, in `state.json`.
`TaskAction.withholdable()` lists the offered actions, `DEPLOY` the first; no surface keeps a list.
#### Scenario: A restart
- **WHEN** jagt restarts while ABC-42 withholds `deploy` **THEN** ABC-42 still withholds it

### Requirement: A task whose next move is withheld waits for the human
A task whose next move is a withheld action SHALL have the human as owner (`MoveOwners`).
The Master and `deploy.onApproval` press nothing, and the task is never stopped as failed.
#### Scenario: An approved task whose deploy is withheld
- **WHEN** ABC-42 is `APPROVED`, `deploy` is withheld and the Master acts or `deploy.onApproval` is on
- **THEN** ABC-42 waits with the human as owner; its status and stop are unchanged

### Requirement: A command withholds or releases an action
`withhold <ticket> [action]` and `withhold release <ticket> [action]` SHALL change the set, one `GlobalCommand` about one task.
An action not withholdable is refused naming the offered ones; the action may be left out where exactly one is offered.
#### Scenario: An action nobody may withhold
- **WHEN** the human types `withhold ABC-42 done` **THEN** it is refused naming `deploy`, and nothing is written

### Requirement: A withheld action is one mark on the card
A card with a withheld action SHALL wear one mark, whatever the action, its hover naming it; the legend has its row.
The withheld verb's own button shows it withheld. The card grows no taller.
#### Scenario: A withheld deploy
- **WHEN** ABC-42 withholds `deploy` **THEN** its card wears the mark, the hover names `deploy`, and the `deploy` button shows it withheld
- **WHEN** the human releases it **THEN** the mark goes
