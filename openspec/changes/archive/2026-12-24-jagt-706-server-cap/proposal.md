## Why

A pod's memory is 2 to 60 GB; a language server alone takes about 2 GB, so a start past the limit lets the kernel kill a process of the container.

## What Changes

- The cgroup memory limit and its use are read through `HostMachine.limits()`; `orchestrator.sessionMemoryMegabytes` sets what one working session is expected to take (default unset: no cap).
- A session due to start waits while the limit less the use is under that size: a new task as a waiting pending start, an existing one as a fresh-start wait. Its card names why. Reviews and reads stay uncapped.
- `jagt.server.yml.dist` sets the size, marked an estimate until the container measurement (JAGT-706 S4).
- Decision 0329 reverses AGENTS.md "never a queue" for starts.

## Capabilities

### Modified Capabilities

- `server-environment`: "A start waits for the memory of one more session on a server" added.
- `board-verbs`: the chips requirement gains the scenario "A start held for memory"; scenarios of it and of the upgrade requirement merge to keep the page under its budget.
