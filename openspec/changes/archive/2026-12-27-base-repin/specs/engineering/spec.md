## MODIFIED Requirements

### Requirement: Every gate stays wired
JaCoCo, PIT, Spotless, Checkstyle, Error Prone, the ArchUnit rule tests, the vulnerability scan and the pins SHALL stay wired into the build or CI.
#### Scenario: A gate is unwired
- **WHEN** a build file or the workflow stops wiring one of them **THEN** `QualityGatesTest` fails naming it
#### Scenario: A pin is dropped or left stale
- **WHEN** a lockfile, checksum, sha, digest or the bot goes, or a base digest lags `base/` **THEN** `PinningTest` or `BasePinFreshnessTest` fails
