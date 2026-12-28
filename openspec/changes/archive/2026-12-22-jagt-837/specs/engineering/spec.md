## MODIFIED Requirements

### Requirement: Tests run at every level of the pyramid
A project SHALL pin its behaviour by unit, property, contract, integration, end-to-end, security and performance tests.
#### Scenario: A level is exercised
- **WHEN** the suites run **THEN** `test` runs units, rules, jqwik reducer properties and `WholeApplicationWiringTest` on the OpenAPI contract
- **AND** `OidcLoginOnTomcatTest` and `PasswordLoginRefusalOnTomcatTest` run over a real servlet; `e2eTest`, `boardTest` and `standTest` end to end
- **AND** the stand's server scenarios fail when app start exceeds 15 s or `/state` p95 of 50 calls exceeds 100 ms
- **AND** `LoopbackOrRootTokenTest`, `NotThePageTest`, `RefusedRequestsTest`, `MasterTokenTest` pin security; board JS: `npm test`, CI's `test` job
#### Scenario: The emulated real-work run
- **WHEN** it runs, by name after a release, server track first **THEN** jagt works two interacting example projects unattended, all on the machine
- **AND** a watching session reads board, `state.json` and logs per step against each case's reaction and end state; a divergence is a finding (0299)
