## ADDED Requirements

### Requirement: A plan lists its files in a Files section
The `plan` step SHALL tell a session to list every file approval lets it create or change as a `## Files` section inside `<details>`, one `- <path>` each
(`protocol/plan/PlanFiles`), and that a changed file left off it, and off every `side-change:` and `agent-file:` line, is quoted to the Master.
#### Scenario: A plan names its files
- **WHEN** ABC-42's session writes its plan **THEN** `plan.md` holds `## Files` with one item per spec delta, code file and test it will write
