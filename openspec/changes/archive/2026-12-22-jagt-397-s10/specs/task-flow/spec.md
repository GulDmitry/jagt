## MODIFIED Requirements

### Requirement: A stalled deploy conflict is the human's
A handed conflict unchanged for `conflictStallMinutes` SHALL go to the Master first where it answers: `act`, `answer` not kept by the human, task
not stopped, no question standing. The stall becomes the session's `QUESTION` at `DEPLOY_CONFLICT`, answered by the Master as any question is
([0134](../../../docs/decisions/0134-a-stalled-deploy-conflict-asks-the-master-first.md)). The `Conflict` SHALL record that it was asked, and the
stall clock restarts then.
#### Scenario: A conflict nobody works, where the Master answers
- **WHEN** ABC-42's deploy worktree, its commits and its pipeline have not changed for `conflictStallMinutes` and the Master acts
- **THEN** no banner: ABC-42's report is a `QUESTION` naming the paths unmerged, its worktree and since when, and the Master answers it
- **AND** the answer is relayed to the same session, and a restart in between asks nothing again
