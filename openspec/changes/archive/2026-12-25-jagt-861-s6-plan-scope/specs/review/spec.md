## ADDED Requirements

### Requirement: A round quotes the changed files its plan leaves unsaid
The Master's round read SHALL quote, beside the diff and before it, each changed file the plan's `## Files` section does not list and no
`side-change:` line of `task_notes.md` names, an agent file counting as named where an `agent-file:` line stands (`service/master/PlanScope`).
It quotes at most 30 and counts the rest. A plan with no `## Files` section is quoted as `plan lists no files`. Where every changed file is listed or
named, or git cannot name the changed files, nothing is quoted.
#### Scenario: A changed file the plan does not list
- **WHEN** ABC-42's plan lists `src/Status.java` and its diff changes `src/Status.java` and `src/Other.java`
- **THEN** each role's round quotes `src/Other.java` in `<plan_scope>`, never `src/Status.java`
#### Scenario: A file the notes own up to
- **WHEN** `task_notes.md` holds `side-change: src/Price.java — first() no longer throws` and the diff changes `src/Price.java`
- **THEN** `src/Price.java` is not quoted
- **WHEN** it holds an `agent-file:` line and the diff changes the repository's agent file **THEN** that file is not quoted
#### Scenario: A plan that lists no files
- **WHEN** ABC-42's plan holds no `## Files` section and its diff changes a file **THEN** the round quotes `plan lists no files`
