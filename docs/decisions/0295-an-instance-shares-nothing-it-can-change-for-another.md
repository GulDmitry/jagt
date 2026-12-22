# 0295 — An instance shares nothing it can change for another

[← decisions](README.md) · rule: [`instances`](../../openspec/specs/instances/spec.md) ·
on [0168](0168-one-data-folder-holds-everything-jagt-writes.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-22.

## Context

- A session tests by running jagt itself while the human runs the live one: a second jagt on the default settings
  took the live port, state, logs, tmux server and migrated an older state folder.
- One data folder holds state, records, logs, marks and the Master's token (0168), so a second folder is a second
  jagt's everything. What stays shared is each project's `.git`: worktrees and branches registered there.

## Decision

- **`orchestrator.instance`** names the instance, default `live`; any other name is an isolated **copy**. It is read from
  `--orchestrator.instance` or `ORCHESTRATOR_INSTANCE` only, never `jagt.yml`, whose place it decides.
- **`live` keeps today's paths and port.** A copy derives each shared resource from its name, or is refused:

  | resource | copy |
  |----------|------|
  | data folder, `state.json`, logs, records, master token, MCP and hook config of sessions | `~/.jagt/instances/<name>/data` |
  | `jagt.yml` | `~/.jagt/instances/<name>/jagt.yml` |
  | session server | socket `jagt-<name>` |
  | older-folder migration | skipped |
  | board port | named by the launch, never the live one or 0 |
  | window, banner, second session host, supervisor unit | refused: `terminal`, `notifier` `none`, no `herdr`, no `launchd` |

- **Refused at start**: `InstanceCheck` (files, port, window, banner) and `CopyHostCheck` (session host, supervisor).
- **One lock per repository** a project names by path (`RepositoryLocks`): `<instance> <pid>` in the folder every checkout
  of that repository shares. A second live instance there is refused; a dead holder's lock is reclaimed.
- **Two commands** in the jar, `instance start <name>` (prints the free port it chose) and `instance stop <name>` (ends the
  process by its pid file after matching its command line, removes the folder): the jar needs no harness.
- A copy's tracker intake, code-host writes, banners and deploy-on-approval are off: its own `jagt.yml` says so.
- **Gradle slots stay machine-wide**: the cap bounds the machine's load, not an instance's files.
- **Ceilings** (0176): `startup-checks` 38, `start-triggers` 59 (the lock event), `spec-capabilities` 58 (`instances`).

## Rejected

- Port 0 for a copy: the MCP, hook and gate URLs are written into worktrees from `server.port` before the server binds.
- A harness script for start and stop: harness files are not tracked, so the commands could not ship with their tests.
- A lock in the data folder: it would exclude nothing, the repository being the shared part.

## Reopen when

- Two copies on one repository are needed: then a worktree namespace per instance replaces the lock.
- A second shared resource turns up that the table does not name.
