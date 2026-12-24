## Why

A pod's memory is 2 to 60 GB; a session at an idle-by-design status holds its CLI and language servers for the whole cache lifetime.

## What Changes

- `agent.endIdleAtTurnEnd` (default false): an idle session ends when its turn ends, not after the cache lifetime. `jagt.server.yml.dist` sets it.
- Out of scope: the cgroup port and the cap on working sessions (JAGT-706 S7, S8, after the S4 measurement).

## Capabilities

### Modified Capabilities

- `server-environment`: "A server session that stopped working ends at its turn's end" added.
