## Why

A task whose worktree pointed at a deleted repository logged `worktree read failed` 106 times in 17 seconds, one WARN per board read.

## What Changes

- A worktree turning unreadable logs WARN once; reading again logs INFO once.
