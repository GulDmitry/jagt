## MODIFIED Requirements
### Requirement: In act the Master decides a stop for a suspected loop
In `roles.master.mode: act` without `lift` in `mine`, a STALLED, SHIPS, ROUNDS, PACE, UNCHANGED_FAILURE or SILENT stop SHALL be asked of the
Master once (`MasterStopJob`). Its first line decides: `lift: <reason>` lifts; `return: <instruction>` lifts and answers the session with it;
`human: <why>` leaves it yours. Any other first line, or a verb with no words after it, is refused and asked again once; still unclear, it
leaves it yours; a stop a read ends ends on it.
#### Scenario: A looping task goes on
- **WHEN** ABC-42 stops on ROUNDS in `act` and the Master answers `lift: each round answered a new report`
- **THEN** the stop is lifted as the Master's and its count starts anew
#### Scenario: The Master returns the task
- **WHEN** it answers `return: fix the fixture, not the test` and the task is not waiting on a plan
- **THEN** the stop is lifted and the session is told the instruction as an answer
#### Scenario: The stop stays yours
- **WHEN** it answers `human: the tree is yours to judge`, answers nothing usable twice, or the stop is a PAUSE, a MISS or an ACCEPTANCE_FAILED
- **THEN** the card keeps `lift the stop` and the Master is not asked about that stop again
#### Scenario: An answer that is no verb
- **WHEN** it answers `I would lift it` or `lift:` first, then `lift: the work moved`
- **THEN** it is asked again once and the second answer decides
#### Scenario: One lift between yours
- **WHEN** the Master lifted ABC-42's stop and the task stops again before your lift or deploy
- **THEN** that stop is yours: the Master lifts one stop per task between your lifts or deploys
- **AND** your lift or deploy restores the Master's one, a deploy too where no stop stands
#### Scenario: The Master holds the stop
- **WHEN** ABC-42 stops on ROUNDS in `act` and the Master was not yet asked
- **THEN** the card is the Master's: `master review`, no badge, `lift` still offered, and nobody is pinged or notified of the stop
- **AND** once the Master was asked and left it, the card is yours: `lift the stop`
#### Scenario: A task the Master left
- **WHEN** the Master left ABC-42 to you, or read its round, and the task stops
- **THEN** the stop is yours and the Master is not asked
