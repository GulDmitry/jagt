# 0353 — A child process's environment and a host read have one holder each

[← decisions](README.md) · rule: [`seams`](../rules/seams.md) · on [0248](0248-a-host-property-is-read-by-the-host-alone.md),
[0285](0285-a-guarantee-has-one-gate.md), [0305](0305-the-exemptions-that-remain-are-named-here.md)

## Status

Proposed 2026-12-25 for register row P17, awaiting the owner's acceptance.
Exception to `env-read-owner` and `env-write-owner`.
Owner approval pending
Reviewer agreement pending

## Context

- Seven classes each built a child's environment: `CommandExecutions`, `ProcessRunner`, `CopyStart`, `WakeLock` and three in `stand`.
- Eight classes read `System.getenv` beside `SystemHost`; 0248 closed the property reads only.
- The register estimates 17 fixes of this class. Each diff read: three are environment faults, fourteen other faults filed beside them.

| fix | fault | what catches it |
|-----|-------|-----------------|
| bf38fe986 | a command's PWD stayed jagt's own | `StartEnvironment` sets PWD with the directory; `process-builder-owner` |
| edc33fa7d | compose shims after the inherited PATH | nothing: a window's `SessionEnvironment` prefix is shell text, not a process start |
| fcf921bd1, f0fd780c5 | TMPDIR under a quota volume; a process-table match on argv | nothing: `entrypoint.sh` is shell; a process-table read has no row |
| the other 13 | memory gate, stack stops, settings, file content, window order, a Gradle probe, a start record | nothing: logic, not an environment |

## Decision

- **`StartEnvironment` (`adapter/host`) builds every child process**: command, directory with its PWD, dropped and added
  variables. `ChildProcesses` still spawns and reaps.
- **`HostMachine.env` answers a read by name**; `ProcessInputs` (`adapter/host`) holds the whole environment for the config.
- **Rows** at 0 over main code, so a test may build its own process: `env-read-owner` (`System.getenv`), `env-write-owner`
  (`ProcessBuilder.environment`), `process-builder-owner` (`new ProcessBuilder`); `env-built-once` ratchets host reads outside `adapter/host`.
- **The stand's children use `StartEnvironment` too**, so a stand child now sees its directory as its PWD.

| row | class | why it stays |
|-----|-------|--------------|
| `env-read-owner` | `SystemHost` | the host's own environment read |
| `env-read-owner` | `Executables` | searches PATH |
| `env-read-owner` | `ProcessInputs` | the config's whole-environment read, before any bean exists |
| `env-read-owner` | `GuardsGateTask` | a Gradle task in `build-logic`, no application context |
| `env-write-owner` | `StartEnvironment` | builds every child's environment |

## Rejected

- A spawn environment on the port: a process is an adapter fact, `core` names no `ProcessBuilder`.
- `SessionEnvironment`'s window prefix inside `StartEnvironment`: it is shell text for a multiplexer window, not a process start.

## Reopen when

- A second class writes a child's environment, or a process-table read (`ps`, `lsof`, `ProcessHandle`) causes a fix: it needs a port first.
