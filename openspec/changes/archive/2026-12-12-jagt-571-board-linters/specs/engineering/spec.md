## MODIFIED Requirements

### Requirement: Every linter rule has one verdict
A rule of PMD, Checkstyle or the board's linters SHALL be on, or off for its aspect's owner or the jagt rule it contradicts.
#### Scenario: A rule is excluded without its row
- **WHEN** `ruleset.xml` excludes a rule absent from `gradle/linters.tsv`, or a row's verdict contradicts the config
- **THEN** `LinterInventoryFitness` fails naming it; `BoardLinterInventoryFitness` holds the board's ESLint, Stylelint and html-validate
