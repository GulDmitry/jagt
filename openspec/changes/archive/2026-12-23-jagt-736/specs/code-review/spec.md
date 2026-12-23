## ADDED Requirements
### Requirement: The code reviewer may read the diff alone first
With `coldRead` on in `roles/code-reviewer/review.yml`, off by default, a first call SHALL see the diff and its tests alone and describe the change.
The review SHALL hold that account against the description, or the approved plan before a ship;
each disagreement SHALL be a finding of severity `wrong`.
The read costs one more call, within `maxDiffLines`.
#### Scenario: The cold read compares the diff alone with the description
- **WHEN** `coldRead` is on and a description says it adds a retry while the diff removes one
- **THEN** the first call holds the diff without the description, and one `wrong` finding names the mismatch
#### Scenario: A cold read of a change its description matches
- **WHEN** `coldRead` is on and the description matches the diff **THEN** the cold read adds no finding
#### Scenario: The cold read is off
- **WHEN** `coldRead` is off **THEN** the reviewer makes one call per read
