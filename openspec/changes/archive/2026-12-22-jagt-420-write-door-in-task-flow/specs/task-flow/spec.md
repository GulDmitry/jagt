## MODIFIED Requirements

### Requirement: In act a deploy conflict is the session's
`DeployConflictJob` SHALL hand the session the conflict's worktree once per press, its own in its brief and its CLI (`AgentProvisioning.admit`);
staged in full it MUST finish the press, `deploy` or `revert` ([0013](../../../docs/decisions/0013-a-deploy-conflict-is-the-sessions-in-act.md)).
#### Scenario: A conflict where the Master acts
- **WHEN** the session stages its resolution in full
- **THEN** jagt finishes the deploy; ABC-42 stopped meanwhile: nothing is pressed, the log says so once (restarts too), the lift's tick finishes it

### Requirement: A stalled deploy conflict is the human's
A handed conflict unchanged for `conflictStallMinutes` SHALL go to the Master first where it answers: `act`, `answer` not kept by the human, task not
stopped, no question standing. The stall becomes the session's `QUESTION` at `DEPLOY_CONFLICT`, answered by the Master as any question is
([0134](../../../docs/decisions/0134-a-stalled-deploy-conflict-asks-the-master-first.md)). The `Conflict` SHALL record the ask, restarting its clock.
#### Scenario: A conflict nobody works, where the Master answers
- **WHEN** ABC-42's deploy worktree, its commits and its pipeline have not changed for `conflictStallMinutes` and the Master acts
- **THEN** no banner: ABC-42's report is a `QUESTION` naming the paths unmerged, its worktree and since when, and the Master answers it
- **AND** the answer is relayed to the same session, and a restart in between asks nothing again

### Requirement: Every kind of move has a class in every state
`flow/MoveClasses` SHALL name the regions each kind of move concerns. Each state of them MUST take it by an edge, ignore it with its why or refuse it
under a name. Else building fails, naming both ([0264](../../../docs/decisions/0264-a-move-has-a-declared-class-in-every-state.md)). A fact move
meeting a state with no class SHALL log `move unclassified` and mark the board's head, as does a broken S1 or S5 (`reducer invariant broken`, the
write standing); a claim or a press MUST be refused.
#### Scenario: A state with no class
- **WHEN** a kind of move has no edge and no declaration for a state of a region it is addressed to
- **THEN** building fails with `move Reported has no class in state lifecycle.DONE`
- **AND** a fact met in production without one is logged and marks the head, taking what edges it has
- **AND** a tick landing ABC-42, stopped by `ROUNDS`, breaks S5 (a stopped task takes only the read its stop names): the log names `Ticked`, the head is marked, the status lands
- **AND** a step landing two statuses breaks S1 (a status change is one fired edge) the same way
