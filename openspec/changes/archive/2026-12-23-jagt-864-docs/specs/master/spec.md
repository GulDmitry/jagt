## MODIFIED Requirements
### Requirement: A project's protected paths are refused to its sessions
`projects.<p>.protectedPaths` SHALL list globs, empty by default, of repository paths its sessions never change.
The tool gate SHALL refuse a session's file write to one (`ProtectedPaths`).
A hand-back whose diff changes one SHALL stop the task as `PROTECTED_PATH`, a human's lift clearing it.
#### Scenario: A session edits a protected path
- **WHEN** `protectedPaths: ["ci/**", ".github/CODEOWNERS"]` and a session writes `ci/lint.yml`
- **THEN** the write is refused naming the path and the key, and nothing is written
#### Scenario: A hand-back changed a protected path
- **WHEN** a hand-back's diff changes `ci/lint.yml` **THEN** the task stops as `PROTECTED_PATH`, its evidence `shop/ci/lint.yml`
- **WHEN** its changed paths are unread **THEN** it stops as well, its evidence `unread`
#### Scenario: A project protects nothing
- **WHEN** `protectedPaths` is unset **THEN** no write is refused and no hand-back stops
