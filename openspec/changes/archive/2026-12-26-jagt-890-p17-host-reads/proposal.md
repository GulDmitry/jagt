## Why

Fourteen places outside `adapter/host` spelled a process-table command, a process lookup or a cgroup path themselves, so a fix to one read missed the others.

## What Changes

- `runtime` names `adapter/host` (`ProcessTable`, `RunningProcesses`) and the stand's `StandHostReads` as the holders of these reads (no scenario changes).
- `CommandsInFlight`, `LsofWorktreeProcesses`, `HerdrViewer`, `TmuxReads` and the stand's `KindInspection`, `UnitInspection`, `KindCluster`, `StandTmux`, `StandCleanup`, `StandTmuxServers` read through them; `env-built-once` falls from 14 to 0.
