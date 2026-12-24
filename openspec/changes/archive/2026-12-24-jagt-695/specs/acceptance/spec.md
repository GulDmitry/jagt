## ADDED Requirements

### Requirement: An ending is logged once with what it checked
Every acceptance ending SHALL log one `acceptance ended` line naming `task`, `sha`, the environment `url` and the `verdict`.
The verdicts are passed, not met, asks, failed, waiting, declined, disputes, disputes again, dropped and gone.
An environment the read named none is `unknown`; an asks or a dispute line carries its `question`.
#### Scenario: An ending logs one line
- **WHEN** acceptance ends ABC-42's check on any verdict **THEN** one line names the task, the sha, the environment url and the verdict
#### Scenario: An asks ending logs its question
- **WHEN** acceptance asks `which user?` on ABC-42 **THEN** its line carries `question` `which user?`
