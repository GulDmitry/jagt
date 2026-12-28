## Why

The teardown command ran at one gate, but a worktree also goes through an orphan delete and through a start that clears a directory a prior run left; both skipped it.
The programs job read `setupCommand` and `installCommand` and not `teardownCommand`.

## What Changes

- An orphan's deletion runs its project's teardown first, as a close does.
- A start runs it in a directory a prior run left at the worktree's path before the cut clears it.
- A husk, a resumed cut's own rollback and a deploy or revert worktree run none: no project command ever ran in them.
- The programs job reads `teardownCommand`'s program as it reads `setupCommand`'s.
