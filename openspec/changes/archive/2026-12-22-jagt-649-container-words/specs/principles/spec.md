## MODIFIED Requirements

### Requirement: A check holds for all code
A check, linter or convention SHALL cover every module and every source set, tests included; a narrower scope SHALL carry its why
([0162](../../../docs/decisions/0162-a-check-holds-for-all-code.md)).
The rule texts an agent reads (role briefs, eval cases, specs, `AGENTS.md`, `docs/rules`) SHALL name no container or service technology.
Only a driver's or engine's own spec or page MAY name it, listed by name in the row `container-words-in-rule-texts`.

#### Scenario: A rule skips the tests
- **WHEN** a fitness function covers only main sources
- **THEN** it is widened to every source set, or its row names why not

#### Scenario: A brief names a container tool
- **WHEN** a role brief, an eval case, a spec or a rule page outside the listed exceptions names `docker`, `compose` or a database
- **THEN** `container-words-in-rule-texts` fails naming the file; the text says the setup's own start, status or stop command
