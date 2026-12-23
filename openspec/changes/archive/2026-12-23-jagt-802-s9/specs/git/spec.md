## MODIFIED Requirements

### Requirement: A repository's change is one snapshot
`WorktreeChanges.snapshot` SHALL read a repository's change once, as a `RepoChange`:
`Read` when git answered (`holdsWork`, `holdsChange`, `newToShip` and `uncommitted` answer from it), `Unreadable` with its cause when git failed.
A caller decides `Unreadable` by name: `ship` refuses one, relaying nothing; only the uncommitted-diff check reads it as clean, since a failed probe must not invert a report.
#### Scenario: Git fails for a repository
- **WHEN** git fails for a worktree **THEN** its snapshot is `Unreadable`; `ship` names the project and records no SHIPPING step
- **AND** the merged-request sweep keeps the repository as holding work, and the owed-request read names it unread
#### Scenario: A job meets an unreadable repository
- **WHEN** reconcile, the ship content or a hostless ship reads one **THEN** it owes a ship; the tracker close is held back, naming the project
- **WHEN** a hand-back reads one **THEN** it holds work, so no round is recorded as no changes, and it holds no uncommitted diff
