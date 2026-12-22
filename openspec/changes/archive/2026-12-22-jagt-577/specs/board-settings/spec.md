## ADDED Requirements

### Requirement: The Projects section lists projects by name
The Projects section of the `jagt.yml` settings dialog SHALL list the registered projects by name, in the English collation the
launch boxes use, whatever order `jagt.yml` holds them in.
#### Scenario: Projects by name
- **WHEN** `jagt.yml` lists `beta` before `alpha`
- **THEN** the Projects section of the settings dialog shows `alpha` first
