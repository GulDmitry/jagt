## ADDED Requirements

### Requirement: A check over its spend ceiling is a budget stop
An acceptance run whose call reached `orchestrator.assistant.maxCostUsd` SHALL stop the task as `BUDGET`, never as `ACCEPTANCE_FAILED`.
The evidence names the call's own words, that key and `jagt.yml`.

#### Scenario: A check over its spend ceiling stops as a budget
- **WHEN** ABC-42's acceptance call ends on `Reached maximum budget ($2.55)`
- **THEN** ABC-42 stops as `BUDGET`, with evidence naming that text, `orchestrator.assistant.maxCostUsd` and `jagt.yml`
- **AND** a lift under the same ceiling stops it again, so the human raises the key and restarts jagt first

## MODIFIED Requirements

### Requirement: An ending is logged once with what it checked
Every acceptance ending SHALL log one `acceptance ended` line naming `task`, `sha`, the environment `url` and the `verdict`.
The verdicts are passed, not met, asks, failed, over budget, waiting, declined, disputes, disputes again, dropped and gone.
An environment the read named none is `unknown`; an asks or a dispute line carries its `question`.
#### Scenario: An ending logs one line
- **WHEN** acceptance ends ABC-42's check on any verdict **THEN** one line names the task, the sha, the environment url and the verdict
#### Scenario: An asks ending logs its question
- **WHEN** acceptance asks `which user?` on ABC-42 **THEN** its line carries `question` `which user?`
