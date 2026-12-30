## MODIFIED Requirements

### Requirement: A later green pipeline ends a red deploy
A deploy SHALL stand on every pipeline holding its commit: its own and the newest finished one on its deploy branch containing it.
A green one SHALL stand for a red own pipeline before any re-run or retry. A conflict held by red pipelines alone ends on it; a merge or
revert conflict SHALL never. `DeployHoldings` alone reads them, `DeployVerdict.over` alone derives the verdict (`deploy-pipelines-one-reader`,
`deploy-verdict-one-function`): the worst wins, red, unreadable, pending, green.

#### Scenario: A later pipeline containing the deploy commit is green
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` on a red deploy pipeline and a later finished one on `dev` containing it is green
- **THEN** the read ends its conflict and the next tick lands ABC-42 on `DEPLOYED`, a question standing on the conflict cleared
- **AND** its session is asked to check the change once, as after any green deploy
- **AND** a later read stands on that green, not on the deploy commit's red, re-running nothing and opening no worktree
- **AND** the deploy commit's own pipeline, its failed jobs run again by anyone, ends it once it reads green
#### Scenario: A later green pipeline while the task is stopped
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` on a red pipeline, stopped by any stop but a pause, and a later one on `dev` holding it is green
- **THEN** the conflict ends and ABC-42 lands `DEPLOYED`, its stall's `UNOWNED` stop ended, the card saying why **AND** a paused task has no read
#### Scenario: A later green exists before the re-run
- **WHEN** ABC-42's deploy commit is red, on the code not yet re-run or on infrastructure, and a later pipeline on `dev` holding it is green
- **THEN** the deploy stands on that green, the red pipeline's jobs are not re-run and no infrastructure retry is counted

#### Scenario: The newest containing pipeline is still red
- **WHEN** the newest finished pipeline on `dev` containing the deploy commit is red, running, not listed or unreadable
- **THEN** ABC-42 stays `DEPLOY_CONFLICT`, its verdict red as for a lone red pipeline, and the next read asks again

#### Scenario: A merge conflict
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` for a merge that conflicts and `dev` has a green pipeline
- **THEN** ABC-42 stays `DEPLOY_CONFLICT`, no pipeline is read, and no tick lands it elsewhere
