## ADDED Requirements

### Requirement: The stand image holds the tools the corpus runs
`base/Dockerfile.stand` or `base/Dockerfile` SHALL install every interpreter and command a corpus project's setup script calls.

#### Scenario: A setup script calls a tool the image lacks
- **WHEN** a setup script of the real-work corpus names an interpreter or command no base recipe installs
- **THEN** `ExampleProjectToolsTest` fails naming the project and the tool
