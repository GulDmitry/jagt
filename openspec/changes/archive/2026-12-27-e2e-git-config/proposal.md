## Why

`git bisect run` and `git rebase --exec` export `GIT_DIR` to their command. An `e2eTest` run in a worktree then ran its fixtures' `git init --bare` and `git config user.email` against the enclosing repository: `core.bare = true` and the e2e user landed in the shared `.git/config`.
The two Master deploy-conflict flows stayed red for days because `testsFor` named no e2e flow for a change to `CodeHost`.

## What Changes

- Every `Test` task of the backend and of `build-logic` unsets the git location variables and sets `GIT_CONFIG_GLOBAL=/dev/null` and `GIT_CONFIG_NOSYSTEM=1` (`gradle/git-test-env.gradle`); `ForkedTestEnvironmentTest` pins it.
- Suite guard `EnclosingRepoConfigUnchanged` fails a suite that changes the shared config of the repository around it, and restores it; the module suites, `e2eTest` and `boardTest` run it.
- `testsFor` prints `:e2eTest --tests '*<Flow>'` for each e2e flow naming a changed main class; a task marked `ext.testsForByName` runs its set by name.
