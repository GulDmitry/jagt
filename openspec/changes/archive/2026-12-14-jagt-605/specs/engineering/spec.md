## ADDED Requirements

### Requirement: A changed rule text has its docs-eval case
A commit adding or changing `AGENTS.md`, a rule page, a spec, a role brief or a skill SHALL carry a docs-eval case whose files name its path.
A `docs-navigation` case SHALL prove a light model finds the text; a `docs-decision` case SHALL prove a mid model follows it.

#### Scenario: A rule text changes with no case
- **WHEN** a commit adds or changes such a text and no case under `.claude/plugin/docs-evals` names its path
- **THEN** `docs-eval-coverage.sh` refuses the commit naming the text; deleted and unchanged texts are not checked
- **AND** `plugin-gate.sh --docs <case>` runs the case on a cold clone, a failed case fixing the text, never the case
