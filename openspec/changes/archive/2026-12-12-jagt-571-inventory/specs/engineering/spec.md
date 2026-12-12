## ADDED Requirements

### Requirement: Every linter rule has one verdict
A rule of PMD or Checkstyle SHALL be on, or off with the tool owning its aspect, or off with the jagt rule it contradicts.
#### Scenario: A rule is excluded without its row
- **WHEN** `ruleset.xml` excludes a rule absent from `gradle/linters.tsv`, or a row's verdict contradicts the config
- **THEN** `linter-inventory` fails naming it
