## ADDED Requirements

### Requirement: A repository's change is one snapshot
`WorktreeChanges.snapshot` SHALL read a repository's change once, as a `RepoChange`:
`Read` when git answered, `Unreadable` with its cause when git failed.
`holdsWork`, `holdsChange`, `newToShip` and `uncommitted` answer from it.
A caller decides `Unreadable` by name and never as clean. `ship` refuses one, relaying nothing.
#### Scenario: Git fails for a repository
- **WHEN** git fails for a worktree **THEN** its snapshot is `Unreadable`; `ship` names the project and records no SHIPPING step
- **AND** the merged-request sweep keeps the repository as holding work, and the owed-request read names it unread

## MODIFIED Requirements

### Requirement: Deploy stops at the first conflict
`deploy` SHALL check every repository deployable before the **first** push, land them in the task's order, and stop at
the first conflict: DEPLOY_CONFLICT, naming both sides from there.
#### Scenario: Conflict
- **WHEN** a conflict: resolve it (`git add`), then `deploy` **THEN** DEPLOY_CONFLICT until you do
#### Scenario: Multi-repo deploy
- **WHEN** `deploy ABC-42` and one conflicts after another landed
- **THEN** the next `deploy` resumes there, or is refused naming the deploy worktree if it was deleted by hand
#### Scenario: Break-off
- **WHEN** it breaks off for something no worktree fixes **THEN** status untouched, naming what is already live

### Requirement: Deploy and revert worktrees live under the data folder
A deploy worktree SHALL be `<data>/tasks/<taskId>/worktrees/<project>-deploy`, a revert one `<project>-revert` beside it.
`hasDeployWorktree` asks git who cut it, `mergeIntoAndPush` **refuses** another repository's, only DEPLOY_CONFLICT resumes.
Every press starts the merge over unless the human's own work sits there
(staged, committed or part done; committed only with its base on the target).
#### Scenario: Orphans
- **WHEN** a live task's deploy and revert worktrees stand under the data folder
- **THEN** they are not listed as orphans; those of a task that is gone are
#### Scenario: Blocked path
- **WHEN** `deploy` keeps refusing over the deploy directory **THEN** names what is in the way; a sibling's worktree by name
- **AND** editor residue is **deleted** (`requireOnlyEditorResidue`); anything else is left and named (`StaleDeployPathException`)
#### Scenario: Where a deploy cuts
- **WHEN** a deploy or revert conflicts in a project at any path
- **THEN** its worktree stands under `<data>/tasks/<taskId>/worktrees/` and nothing is created beside the repository

### Requirement: Ship hands the work to the agent
`ship` SHALL send ONE `ShipService` instruction for every repository holding work (changed in its worktree or ahead of
its target): commit, push, open or update a request against its own target, every link in one `update_agent_status`
(`reviewRequests`; a bare url only for a one-repository task). jagt calls no host and writes no git; the task waits in SHIPPING.
A repository whose `codeHost` is `none` is asked for the push alone and no request, one with no `remote` for neither.
#### Scenario: Ship
- **WHEN** `ship ABC-42` **THEN** a commit, push and request per repository onto its base
- **AND** where `codeHost` is `none`, a push alone: the session reports REVIEW_PENDING and `deploy` is next
#### Scenario: A task no ticket names
- **WHEN** `ship` runs on a task with no ticket link
- **THEN** the agent writes one short imperative sentence as first commit and request title, never the task's name nor its cut instructions
- **AND** a ticketed task's title stays the pattern over its key and summary
#### Scenario: No request to open
- **WHEN** every repository has `codeHost` `none` or no `remote`, and none holds unpublished work
- **THEN** REVIEW_PENDING offers the deploy, read from the configuration and the worktrees each time; a sweep never asks them for a request
- **AND** nothing to ship or deploy is no failure (`NothingToDeployException`, `holdsWork`): passed over and named, no request opened

### Requirement: A new base is reported by the session
A session that rebased onto a new base on the human's or the Master's word SHALL report it with `retarget_task`;
jagt records it (`TaskRetarget`) only once origin has the branch and every worktree's HEAD holds it.
A ship SHALL refuse, relaying nothing, when HEAD holds commits of a remote branch its target lacks, other than the task's own.
#### Scenario: A task stacked on another
- **WHEN** ABC-42's session rebases onto `ABC-41` and calls `retarget_task` with it
- **THEN** ship targets `ABC-41`, and the diff is read against it
#### Scenario: A base the worktree does not stand on
- **WHEN** `retarget_task` names a branch origin lacks, or one HEAD does not hold **THEN** it is refused and the base stays
#### Scenario: A HEAD standing on an unrecorded base
- **WHEN** ship ABC-42 finds HEAD holding commits of `origin/ABC-41`, or patch-id copies under new SHAs, that `main` lacks
- **THEN** ship is refused naming `ABC-41` and `retarget_task`, and no SHIPPING step is recorded
- **WHEN** `retarget_task` recorded `ABC-41` **THEN** ship is relayed with `merges into ABC-41`
- **WHEN** HEAD holds only the target's commits and its own **THEN** ship is relayed as today
