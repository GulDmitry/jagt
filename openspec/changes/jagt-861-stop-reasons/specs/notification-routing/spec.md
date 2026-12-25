## REMOVED Requirements

### Requirement: A stop's reason picks its point and names who ends it
**Reason**: Its `design` and `missing-check` reasons have no writer, so its design-stop scenario can never occur; the requirement is rewritten for the five reasons code raises.
**Migration**: Replaced by "A stop's reason, one of five, picks its point and names who ends it".

## ADDED Requirements

### Requirement: A stop's reason, one of five, picks its point and names who ends it
A stop trigger SHALL carry a reason or none: `not-reproducible`, `budget`, `protected-path`, `loop` or `infra`.
Each reason has the built-in point `stopped-<reason>`. A stop with a reason SHALL tell that point where `notifications.points` routes it,
else `stopped`; a stop with no reason tells `stopped`.
`notifications.stops.<reason>.role` names who can end that stop; `{who}` fills it, empty where unset.
A key naming no reason SHALL refuse startup.
#### Scenario: A budget stop is routed to its role
- **WHEN** `stopped-budget` is routed to `team`, `notifications.stops.budget.role` is `budget owner` and ABC-42 stops with reason `budget`
- **THEN** `team` is told once with `{who}` as `budget owner` and `stopped` is not told for that stop
#### Scenario: A reason nobody routes
- **WHEN** ABC-42 stops on `protected-path` and only `stopped` is routed **THEN** `stopped` is told as before
#### Scenario: An unknown reason
- **WHEN** `notifications.stops` holds the key `cost` **THEN** startup refuses naming it and the five reasons
