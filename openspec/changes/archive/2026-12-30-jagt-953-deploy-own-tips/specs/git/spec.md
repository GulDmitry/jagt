## MODIFIED Requirements

### Requirement: A new base is reported by the session
A session that rebased onto a new base on the human's or the Master's word SHALL report it with `retarget_task`; jagt records it (`TaskRetarget`)
only once origin has the branch and every worktree's HEAD holds it. A ship SHALL refuse, relaying nothing, when HEAD holds commits of a remote
branch its target lacks, other than the task's own: commits up to a tip jagt's deploy merged (`OwnTips`) are its own on any branch.
#### Scenario: A task stacked on another
- **WHEN** ABC-42's session calls `retarget_task` with `ABC-41` **THEN** ship targets `ABC-41` (`merges into ABC-41`), the diff read against it
#### Scenario: A base the worktree does not stand on
- **WHEN** `retarget_task` names a branch origin lacks, or one HEAD does not hold **THEN** it is refused and the base stays
#### Scenario: A HEAD standing on an unrecorded base
- **WHEN** ship ABC-42 finds HEAD holding commits of `origin/ABC-41`, or patch-id copies under new SHAs, that `main` lacks
- **THEN** ship is refused naming `ABC-41` and `retarget_task`, and no SHIPPING step is recorded
- **WHEN** HEAD holds only the target's commits and its own **THEN** ship is relayed as today
- **WHEN** ABC-42 was deployed to `dev` and its session adds a review fix **THEN** ship relays it and names no unrecorded base
