## ADDED Requirements

### Requirement: project.contexts declares the homes of the code
`project.contexts` SHALL map each home's name to a `kind`, a `packages` list and a `capabilities` list; the two lists are optional.
The `kind` SHALL be one of `core`, `supporting`, `generic`, `layer`, `family` and `kernel`; a pattern SHALL NOT be blank.
A pattern `a.b` names package `a.b` only, `a.b..` names it and every package below.
A file with no `contexts` key SHALL load with an empty map.
#### Scenario: A home holds a key outside its three
- **WHEN** a home holds a key other than `kind`, `packages` and `capabilities`
- **THEN** loading fails with a `FitnessConfigException` naming `project.contexts.<home>.<key>`
#### Scenario: A home lacks its kind or names an unknown one
- **WHEN** a home has no `kind`, or a `kind` outside the six
- **THEN** loading fails with a `FitnessConfigException` naming `project.contexts.<home>.kind`
#### Scenario: A pattern list holds a blank pattern or a wrong type
- **WHEN** `packages` or `capabilities` is no list, or holds a blank text
- **THEN** loading fails with a `FitnessConfigException` naming `project.contexts.<home>.packages` or `.capabilities`
#### Scenario: A valid block
- **WHEN** a home of kind `kernel` holds one package pattern **THEN** loading keeps its kind, packages and capabilities
