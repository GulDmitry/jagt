## MODIFIED Requirements

### Requirement: A deploy pipeline red on the code goes to the session
A pipeline red on the code SHALL be re-run once per commit jagt pushed, kept on the deployment's target across a restart
([0133](../../../docs/decisions/0133-a-red-deploy-pipeline-is-rerun-once.md)); the deploy stays open. Red after its re-run, or refused
one with no second try, the read SHALL only record it; the tick hands the session the deploy worktree: `DEPLOY_CONFLICT`, as any deploy
conflict ([task-flow](../task-flow/spec.md#requirement-in-act-a-deploy-conflict-is-the-sessions)).

#### Scenario: The deploy pipeline is red on the code
- **WHEN** a failed job of the pipeline on ABC-42's deploy commit failed its script
- **THEN** its failed jobs are re-run once and the deploy stays open
- **AND** a restart in between re-runs nothing again

#### Scenario: The re-run is red again
- **WHEN** the pipeline on ABC-42's deploy commit is red again after its re-run, job `verifyBuild` failing its script
- **THEN** the next tick lands ABC-42 on `DEPLOY_CONFLICT`, its line reads `red pipeline on the deploy commit: proj 01234567, failed verifyBuild
  (script_failure)`, its worktree cut from `dev` as it stands
- **AND** where the Master acts the session is handed that worktree once; in `judge` the card says NEEDS YOU and nothing is pressed

#### Scenario: The session fixes the merge result
- **WHEN** the session stages its fix in full in the deploy worktree
- **THEN** the next `deploy` commits it and pushes it to `dev`, never the session, and ABC-42 is `DEPLOYED` on the new commit
- **AND** the pipeline is read on the commit pushed, re-run once if red on the code, and the session is asked once it is green

#### Scenario: A press before the fix
- **WHEN** a `deploy` is pressed on ABC-42 while nothing is staged in its fix worktree
- **THEN** it is refused, saying the deploy waits on the session's fix in that worktree
- **AND** the worktree and the status stay

#### Scenario: The deploy worktree cannot be opened
- **WHEN** the pipeline is red on the code after its re-run and the worktree path holds a checkout jagt did not cut
- **THEN** the deploy stays open, its line says why, and the next read tries again
