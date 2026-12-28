## MODIFIED Requirements

### Requirement: A plan may list its files
`plan.md` MAY hold a `## Files` section, one `- <path>` item per file the approved plan lets the session create or change, an optional ` — <why>` after the path
(`protocol/plan/PlanFiles`). A path ending in `/` names a folder and every path under it. No line of the section SHALL be a violation.

#### Scenario: A plan lists its files
- **WHEN** `plan.md` holds `## Files` with `- src/Status.java — the new field` and `- docs/` **THEN** `src/Status.java` and every path under `docs/` are listed
- **AND** the report is accepted whatever the section holds
#### Scenario: A plan with no files section
- **WHEN** `plan.md` holds no `## Files` section **THEN** the plan lists no files, and the report is accepted as before
