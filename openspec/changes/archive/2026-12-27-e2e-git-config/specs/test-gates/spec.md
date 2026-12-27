## ADDED Requirements

### Requirement: A suite touches only its own repositories
A forked test run SHALL see no git location variable and no user or system git config.
A suite SHALL leave the git config of the repository around it as it found it.
Governs: `orchestrator-backend/gradle/git-test-env.gradle`
Governs: `orchestrator-backend/usecase/src/testFixtures/java/dev/jagt/orchestrator/testing/EnclosingRepoConfigUnchanged.java`

#### Scenario: A suite runs inside a git command
- **WHEN** `git bisect run` or `git rebase --exec` runs a suite, and so exports `GIT_DIR`
- **THEN** the test fork sees no `GIT_DIR`, `GIT_WORK_TREE`, `GIT_COMMON_DIR`, `GIT_INDEX_FILE`, `GIT_OBJECT_DIRECTORY` or `GIT_PREFIX`
- **AND** `GIT_CONFIG_GLOBAL` is `/dev/null` and `GIT_CONFIG_NOSYSTEM` is `1`

#### Scenario: A suite writes the config around it
- **WHEN** a suite ends with the git config of the repository around its working directory, a worktree's shared one included, changed
- **THEN** `EnclosingRepoConfigUnchanged` restores it and fails the suite naming the file
