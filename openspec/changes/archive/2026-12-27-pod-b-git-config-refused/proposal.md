## Why

A session ran `git config user.name` in its worktree. A worktree shares the repository's config, so the write changed what every worktree's git obeys: the trusted-state read parked the task and the Master's and the code reviewer's reads of it failed.

## What Changes

- `ToolGate` refuses a `git config` write but one given `--worktree`; reads pass.
- The session's `<hard_safety>` tells a session to write no git config and to ask where a commit finds no identity.
- The `git` requirement `ToolGate refuses a git config write` and the `git-trust` requirement `A session writes no git config` state it.
