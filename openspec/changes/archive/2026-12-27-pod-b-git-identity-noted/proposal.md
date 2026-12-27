## Why

A host with no global `user.name` or `user.email` fails every task's commit, and a session may not set one. The start said nothing, so the first failure came in a task.

## What Changes

- The start notes, once and without refusing, each of `user.name` and `user.email` the host's global git config leaves unset, with the command that sets it.
- The `startup` requirement `A host with no commit identity is said at start` states it, beside the `lsof` note in `ToolchainCheck`.
