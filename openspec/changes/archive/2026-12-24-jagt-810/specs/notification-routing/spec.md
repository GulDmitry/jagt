## ADDED Requirements

### Requirement: A stop's reason picks its point and names who ends it
A stop trigger SHALL carry a reason or none: `design`, `not-reproducible`, `budget`, `protected-path`, `missing-check`, `loop` or `infra`.
Each reason has the built-in point `stopped-<reason>`. A stop with a reason SHALL tell that point where `notifications.points` routes it,
else `stopped`; a stop with no reason tells `stopped`. `notifications.stops.<reason>.role` names who can end that stop; `{who}` fills it, empty where unset.
A key naming no reason SHALL refuse startup.
#### Scenario: A design stop is routed to its role
- **WHEN** `stopped-design` is routed to `team`, `notifications.stops.design.role` is `design approver` and ABC-42 stops with reason `design`
- **THEN** `team` is told once with `{who}` as `design approver` and `stopped` is not told for that stop
#### Scenario: A reason nobody routes
- **WHEN** ABC-42 stops on `budget` and only `stopped` is routed **THEN** `stopped` is told as before
#### Scenario: An unknown reason
- **WHEN** `notifications.stops` holds the key `cost` **THEN** startup refuses naming it and the seven reasons
