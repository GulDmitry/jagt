# 0380 — The last untyped port reads answer a `Reading`

[← decisions](README.md) · spec: [`principles`](../../openspec/specs/principles/spec.md) · on
[0361](0361-a-port-read-answers-a-reading.md), [0376](0376-a-code-host-read-answers-billed-through-one-mapping.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26 for register row P15.

## Context

- `port-reads-typed` stood at 9: three `WindowScreen` reads and `WindowStream.open` answered `Optional` and threw on a failed read; `HostMachine`
  and `EnvironmentProbe` answered the machine's own facts and a yes/no probe.
- A caller catching the throw took a window it could not read for a window with nothing on it (`DraftReads.shown` answered an empty screen).
- 0376 reopens once `ReviewReader` hands a `Billed` to its callers.

## Decision

- **`screenOf`, `exitTail`, `agentCommand` and `WindowStream.open` answer a `Reading`**: `Gone` where no window holds the task, `Unreadable`
  where the window is there and fails. `adapter/process/WindowReads` maps the adapters' throw to `Unreadable` once, for tmux and herdr.
- **Each caller names what it does with an `Unreadable`**: `DraftReads` finds no draft, prompt, work or nudge on it; the board's screen read is
  refused; `SessionProbe` carries no command and an unread exit tail; `LiveReads.lastLine` is empty.
- **`ReviewReader` answers `Billed`**; `ReviewRound` settles the code host's reach on `Refused`;
  `TaskResume` and `RequestClosedRead` read the `Reading`.
- **`HostMachine` and `EnvironmentProbe` are no outside read**: the machine's own facts cannot fail to be read, and a probe's `false` is its answer.
  They join the ports `PortReadsFitness` lists as no read.
- **`taskWindowState` and `lastWindowActivityMillis` answer a `Reading` too**: `MISSING` and the zero activity of an absent window are `Gone`;
  `PortReadsFitness` counts an `int`, `long`, `double` or enum answer as untyped, and a grant (`AgentProvisioning.admit`) is no read.
- **`port-reads-typed` falls 9 to 0**; the row stays as a `max 0` gate.

## Rejected

- A `Reading` for `HostMachine.env` and `onPath`: no caller could do anything with an `Unreadable` of the process's own environment.
- Keeping the throw beside the `Reading`: two answers for one failure.

## Reopen when

- A port read outside the exemption list answers an `Optional`, a boolean or a collection.
- `Reading.Unreadable` carries the failure sentence: the callers then log it instead of the cause name.
