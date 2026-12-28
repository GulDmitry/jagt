## MODIFIED Requirements

### Requirement: Documents stay inside their budgets and link true
A rule, a page, a decision and a spec SHALL stay within their line budgets, and every relative link and anchor SHALL reach its target.
Governs: `openspec/specs/**`, `docs/rules/**`, `docs/decisions/**`
#### Scenario: A document outgrows its budget
- **WHEN** a decision passes 50 lines, a rule 100 or a page 200 **THEN** `decision-lines`, `rule-lines` or `page-lines` fails naming it
#### Scenario: A link is broken
- **WHEN** a tracked page's link, an anchor or a code `../` path literal reaches nothing **THEN** `DocLinksTest` or `RepositoryPathLiteralsTest` fails
