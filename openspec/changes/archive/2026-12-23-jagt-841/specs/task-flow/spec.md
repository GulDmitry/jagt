## MODIFIED Requirements

### Requirement: In act a deploy conflict is the session's
`DeployConflictJob` SHALL hand the session the conflict's worktree once per press, in its brief and its CLI (`AgentProvisioning.admit`);
staged in full it MUST finish the press, `deploy` or `revert` ([0013](../../../docs/decisions/0013-a-deploy-conflict-is-the-sessions-in-act.md)).
A resolution MUST keep both sides' changes, else the session reports `outcome=question`, taking no side.
A review round relayed meanwhile MUST go below the conflict's brief in `task_context.md`, the conflict first.
#### Scenario: A conflict where the Master acts
- **WHEN** a review round is relayed while ABC-42's conflict has unmerged paths, then the session stages its resolution in full
- **THEN** the round went below the conflict's brief, and jagt finishes the deploy
- **AND** ABC-42 stopped meanwhile: nothing is pressed, the log says so once (restarts too), the lift's tick finishes it
- **WHEN** another task's deployed change and ABC-42's set one value two ways
- **THEN** the session reports `question` naming the other task and takes neither side
