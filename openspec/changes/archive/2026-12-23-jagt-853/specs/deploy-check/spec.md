## MODIFIED Requirements
### Requirement: A later green pipeline ends a red deploy
A deploy conflict held by red pipelines alone SHALL be read while it stands: the newest finished pipeline containing the deploy commit on each
held deploy branch. Green on every one, the read SHALL only end those holds and the tick lands `DEPLOYED`; else it stands, re-running nothing and
opening no worktree. A merge or revert conflict SHALL never end by this read. A deploy red on the code, not yet re-run, SHALL stand on such a
later green too. `ConflictEnding` alone SHALL say which reads end a conflict, by its cause and by the stop it stands under.

#### Scenario: A later pipeline containing the deploy commit is green
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` on a red deploy pipeline and a later finished one on `dev` containing it is green
- **THEN** the read ends its conflict and the next tick lands ABC-42 on `DEPLOYED`, a question standing on the conflict cleared
- **AND** its session is asked to check the change once, as after any green deploy
- **AND** a later read stands on that green, not on the deploy commit's red, re-running nothing and opening no worktree
- **AND** the deploy commit's own pipeline, its failed jobs run again by anyone, ends it once it reads green

#### Scenario: A later green exists before the re-run
- **WHEN** the pipeline on ABC-42's deploy commit is red on the code, not yet re-run, and a later one on `dev` containing it is green
- **THEN** the deploy stands on that green and the red pipeline's jobs are not re-run

#### Scenario: The newest containing pipeline is still red
- **WHEN** the newest finished pipeline on `dev` containing the deploy commit is red, or the host lists none or cannot be read
- **THEN** ABC-42 stays `DEPLOY_CONFLICT` and the next read asks again

#### Scenario: A merge conflict
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` for a merge that conflicts and `dev` has a green pipeline
- **THEN** ABC-42 stays `DEPLOY_CONFLICT`, no pipeline is read, and no tick lands it elsewhere
