## MODIFIED Requirements
### Requirement: Tests run at every level of the pyramid
A project SHALL pin its behaviour by unit, property, contract, integration, end-to-end, security and performance tests.
#### Scenario: A level is exercised
- **WHEN** the suites run **THEN** `test` runs units, rules, jqwik reducer properties and `WholeApplicationWiringTest` on the OpenAPI contract
- **AND** `OidcLoginOnTomcatTest` and `PasswordLoginRefusalOnTomcatTest` run over a real servlet; `e2eTest`, `boardTest` and `standTest` end to end
- **AND** the stand's server scenarios fail when app start exceeds 15 s or `/state` p95 of 50 calls exceeds 100 ms
- **AND** `LoopbackOrRootTokenTest`, `NotThePageTest`, `RefusedRequestsTest`, `MasterTokenTest` pin security; board JS: `npm test`, CI's `test` job
#### Scenario: A jqwik property takes the jqwik Tag
- **WHEN** a test class declares `@Property` or `@Example` and names `org.junit.jupiter.api.Tag`
- **THEN** `jupiter-tag-on-jqwik-test` fails naming the file
#### Scenario: The emulated real-work run
- **WHEN** it runs, by name after a release, server track first **THEN** jagt works two interacting example projects unattended, all on the machine
- **AND** a watching session reads board, `state.json` and logs per step against each case's reaction and end state; a divergence is a finding (0299); a live run's human approves plans, deploys and answers each question once, and it ends on `finish`, every task finished or 40 minutes (`-Plimit`), its record naming which
#### Scenario: The simulated world misses a job or a port
- **WHEN** a `BackgroundJob` or a capability is imported by no file of the world in `job/fault`, or a port it answers has no contract-held fake
- **THEN** `jobs-outside-simulation` or `ports-unfaked-in-simulation` fails when its count rises, and asks to lower it when it falls
#### Scenario: A seeded run of any steps
- **WHEN** `FaultScheduleProperties` plays the steps one seed names: faults, presses, host reads, polls, ticks and restarts
- **THEN** after every step the invariants S1 to S7 hold, nothing is told twice and no ERROR line is logged
- **AND** a failure prints its seed and steps, and the same seed replays the same trace
