## ADDED Requirements

### Requirement: A stop on the usage limit ends on its reset
A `SILENT` stop whose session halt is a failed turn naming the CLI's `rate-limit-error` SHALL end once the last usage read shows its reset past.
#### Scenario: A stop on the usage limit ends on its reset
- **WHEN** ABC-42 stands `SILENT` on a `rate-limit-error` turn and its 5h window reset a minute ago **THEN** the next beat ends the stop
