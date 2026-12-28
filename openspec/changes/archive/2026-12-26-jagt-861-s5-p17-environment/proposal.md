## Why

Seventeen fixes met a start whose PWD, TMPDIR, compose project, cgroup read or process-table read had no single holder. `StartEnvironment` and rows `env-read-owner`, `env-write-owner`, `process-builder-owner` hold the environment; the cgroup and process-table reads had no row.

## What Changes

- Row `env-built-once` counts cgroup and process-table reads outside `adapter/host`, ratcheted to its measured count.
- A contract test starts a real child and asserts its PWD, `TMPDIR` and compose project name.
- No behaviour changes.
