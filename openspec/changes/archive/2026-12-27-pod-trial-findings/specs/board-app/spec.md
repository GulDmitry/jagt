## ADDED Requirements

### Requirement: A folder the root lacks is served without a warning
Each folder the backend serves from the root (`i18n/`, `board.dir`) SHALL be registered with a trailing slash, whether or not the folder exists yet.

#### Scenario: A root without an i18n folder
- **WHEN** the root holds no `i18n/` folder and the backend starts
- **THEN** the folder is registered as a location ending in `/`, so Spring appends none and logs no warning
