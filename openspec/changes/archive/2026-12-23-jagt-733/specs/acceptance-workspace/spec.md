## ADDED Requirements
### Requirement: A flows setup runs when its lock files change
With `flows.setup`, jagt SHALL run it in `flows.path`, under `flows.timeout`, before the flows command.
It runs when the SHA-256 of the `flows.lock` files, in listed order, differs from the mark `jagt/setup-<role>`, or none exists.
With no `lock` it runs every time. The mark is written after a success only.
A setup that fails or times out, or a lock file jagt cannot read, skips the flows command.
#### Scenario: A lock file changed
- **WHEN** `setup` is `[npm, ci]`, `lock` is `[package-lock.json]` and its hash differs from the mark, or no mark exists
- **THEN** `npm ci` runs in `flows.path`, then the flows command, and the mark holds the new hash
#### Scenario: A lock file unchanged
- **WHEN** the hash of the `lock` files equals the mark
- **THEN** the setup does not run and the flows command does
#### Scenario: A setup that does not finish
- **WHEN** the setup exits non-zero, passes `flows.timeout`, or a `lock` file cannot be read
- **THEN** every flow is unprovable with that reason, the flows command does not run and the mark stays as it was
#### Scenario: No lock
- **WHEN** `setup` is set and `lock` is not
- **THEN** the setup runs before every flows run
