## MODIFIED Requirements

### Requirement: A stall the Master does not settle is told to the human
A stall after the Master was asked, or one it does not answer, SHALL tell you once per stall; in `act` with `answer` not kept it stops `UNOWNED`.
A worktree moved since the last telling makes the next stall new. Its card SHALL name the paths unmerged, where and since when, across a restart
(its `Conflict`, [0063](../../../docs/decisions/0063-a-stalled-deploy-conflict-is-the-humans.md)); a status past it clears it.
#### Scenario: A stall nobody settles
- **WHEN** ABC-42's deploy worktree has not changed for `conflictStallMinutes`, since the Master was asked or with the Master not answering (`judge`)
- **THEN** one banner, and the card says NEEDS YOU with its unmerged paths, its worktree and since when
- **WHEN** ABC-42's deploy worktree moved after the banner, then has not changed for `conflictStallMinutes`
- **THEN** one more banner, and the card says NEEDS YOU again
- **WHEN** the Master acts, `mine` keeps no `answer` and the stall outlives the Master's answer **THEN** ABC-42 stops `UNOWNED` naming `answer`
