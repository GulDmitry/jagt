## RENAMED Requirements
- FROM: `### Requirement: A stop's reason, one of five, picks its point and names who ends it`
- TO: `### Requirement: A stop's reason picks its point and names who ends it`

## MODIFIED Requirements

### Requirement: A stop's reason picks its point and names who ends it
A stop trigger SHALL carry a reason or none: `not-reproducible`, `budget`, `protected-path`, `loop`, `infra` or `unowned`.
Each reason has the built-in point `stopped-<reason>`. A stop with a reason SHALL tell that point where `notifications.points` routes it,
else `stopped`; a stop with no reason tells `stopped`.
`notifications.stops.<reason>.role` names who can end that stop; `{who}` fills it.
A key naming no reason SHALL refuse startup.
#### Scenario: A budget stop is routed to its role
- **WHEN** `stopped-budget` is routed to `team`, `notifications.stops.budget.role` is `budget owner` and ABC-42 stops with reason `budget`
- **THEN** `team` is told once with `{who}` as `budget owner` and `stopped` is not told for that stop
#### Scenario: A reason nobody routes
- **WHEN** ABC-42 stops on `protected-path` and only `stopped` is routed **THEN** `stopped` is told as before; `{who}` is empty
#### Scenario: An unknown reason
- **WHEN** `notifications.stops` holds the key `cost` **THEN** startup refuses naming it and the six reasons
#### Scenario: A step no one holds names the key
- **WHEN** ABC-42 stops `unowned` and `notifications.stops.unowned.role` is unset **THEN** `{who}` is `nobody: roles.master.mine`
