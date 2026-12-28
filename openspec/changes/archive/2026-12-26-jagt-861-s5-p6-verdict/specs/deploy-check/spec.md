## MODIFIED Requirements

### Requirement: A later green pipeline ends a red deploy
A deploy SHALL stand on every pipeline holding its commit: its own and the newest finished one on its deploy branch containing it.
A green one SHALL stand for a red own pipeline, on the code or on infrastructure, before any judgement, re-run or retry.
A conflict held by red pipelines alone ends on it; a merge or revert conflict SHALL never.
`DeployHoldings` alone reads them (`deploy-pipelines-one-reader`), `DeployVerdict.over` alone derives their verdict
(`deploy-verdict-one-function`); `ConflictEnding` names every read that ends a conflict.

#### Scenario: A later pipeline containing the deploy commit is green
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` on a red deploy pipeline and a later finished one on `dev` containing it is green
- **THEN** the read ends its conflict and the next tick lands ABC-42 on `DEPLOYED`, a question standing on the conflict cleared
- **AND** its session is asked to check the change once, as after any green deploy
- **AND** a later read stands on that green, not on the deploy commit's red, re-running nothing and opening no worktree
- **AND** the deploy commit's own pipeline, its failed jobs run again by anyone, ends it once it reads green

#### Scenario: A later green exists before the re-run
- **WHEN** ABC-42's deploy commit is red, on the code not yet re-run or on infrastructure, and a later pipeline on `dev` holding it is green
- **THEN** the deploy stands on that green, the red pipeline's jobs are not re-run and no infrastructure retry is counted

#### Scenario: The newest containing pipeline is still red
- **WHEN** the newest finished pipeline on `dev` containing the deploy commit is red, or the host lists none or cannot be read
- **THEN** ABC-42 stays `DEPLOY_CONFLICT` and the next read asks again

#### Scenario: A merge conflict
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` for a merge that conflicts and `dev` has a green pipeline
- **THEN** ABC-42 stays `DEPLOY_CONFLICT`, no pipeline is read, and no tick lands it elsewhere

#### Scenario: The pipelines holding a commit disagree
- **WHEN** ABC-42's deploy commit is red and the later pipeline on `dev` holding it is running or cannot be read
- **THEN** the verdict is red, never pending or unreadable, and the red is judged as for a lone red pipeline
- **AND** of the pipelines still required, any red wins, else any unreadable, else green only when every one is green, else pending
