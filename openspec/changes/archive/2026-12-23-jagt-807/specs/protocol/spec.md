## ADDED Requirements

### Requirement: A project's required checks leave output
`projects.<p>.requiredChecks` SHALL name the checks of a project that must leave output; empty by default. A verify run whose output lacks a listed
name, or a project listing one with no `verifyCommand`, SHALL be refused at `VERIFYING` as a failed check naming the check and the project. A `ship`
SHALL be refused naming the check while the task's `unverified` list names one the project lists.
#### Scenario: A verify run left no output of a required check
- **WHEN** a project lists `requiredChecks: [e2e]` and its verify run exits 0 with no `e2e` in its output
- **THEN** the round goes back to the session as a failed check naming `e2e` and the project, and the hand-back does not reach you
#### Scenario: A required check with no verify command
- **WHEN** a project lists `requiredChecks: [e2e]` and sets no `verifyCommand`
- **THEN** a hand-back is refused as a failed check naming `e2e`
#### Scenario: A required check left output
- **WHEN** a verify run exits 0 and its output names every listed check **THEN** the round is verified
#### Scenario: A ship past a required check
- **WHEN** a task's `unverified` list names `e2e` and the project lists `requiredChecks: [e2e]` **THEN** `ship` is refused naming `e2e` and nothing is relayed
#### Scenario: Nothing listed
- **WHEN** a project lists no `requiredChecks` **THEN** its hand-back and ship behave as before
