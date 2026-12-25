## ADDED Requirements

### Requirement: A finished task names the versions it ran under
`done` SHALL stamp the finished row with the digest of each role's brief in force, by role id, and the model of the Master, absent where it inherits the CLI's.
A row written before stamps SHALL read as unstamped. The stamp spends no tokens.
`stats` SHALL count the Master's verdicts per brief digest and model: judged, passed, passed then reverted, failed then deployed.
#### Scenario: A finished task names its briefs
- **WHEN** `done` retires ABC-42 while `roles/master/brief.md` is in force and the Master's model is `opus`
- **THEN** its row holds the digest of each role's brief and `masterModel` `opus`
- **AND** a row written before stamps reads as unstamped
#### Scenario: Stats groups Master verdicts by version
- **WHEN** finished tasks ran under two master briefs, and one has no stamp
- **THEN** `stats` lists each brief digest and model with its counts, and `unstamped` for the row with none
- **AND** it lists nothing where no finished task was judged

### Requirement: A disagreement names the brief it ran under
A collected Master disagreement SHALL end its subject with the master brief digest of its row, so a class stays one class across versions.
A row with no stamp adds nothing.
#### Scenario: A disagreement names the brief it ran under
- **WHEN** a task passed under master brief `3f2a9c1b0d4e` and was reverted
- **THEN** the item's subject reads `passed then reverted (master brief 3f2a9c1b0d4e)`
