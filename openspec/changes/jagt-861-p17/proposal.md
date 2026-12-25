## Why

Seven classes each built a child process's environment, and eight read `System.getenv` beside the host. Each dropped or reordered a
variable its own way; the stand's children kept jagt's PWD.

## What Changes

- `StartEnvironment` builds every child process: directory with its PWD, dropped and added variables.
- `HostMachine.env` answers every read of jagt's environment by name; `ProcessInputs` holds it whole for the config.
- Rows `env-read-owner`, `env-write-owner` and `process-builder-owner` hold both at 0 over main code (decision 0353).
- A stand child sees its directory as its PWD.
