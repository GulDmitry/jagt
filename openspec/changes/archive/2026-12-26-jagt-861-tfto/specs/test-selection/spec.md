## ADDED Requirements
### Requirement: A printed line runs on the host that prints it
`testsFor` SHALL resolve the time-limit binary once from PATH, `timeout` first, else `gtimeout`, and print every line with the resolved name.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/Timeout.java`
#### Scenario: The host has only gtimeout
- **WHEN** PATH holds `gtimeout` and no `timeout` **THEN** every printed line begins `gtimeout <seconds>`; with both, `timeout` is used
#### Scenario: The host has neither binary
- **WHEN** PATH holds neither **THEN** lines print with no prefix and stderr says `tests-for: no timeout or gtimeout on PATH`
