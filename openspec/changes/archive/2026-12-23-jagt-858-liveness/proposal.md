## Why

Session liveness took about 80 fixes: each reader weighed a hook, a screen, a transcript and a window its own way.
[0316](../../../docs/decisions/0316-session-liveness-is-one-value-derived-from-signs.md) makes the phase one function of the stored signs.

## What Changes

- `flow/session/Liveness.phase` is the one function naming a phase; no reader names a `SessionPhase` value.
- A CLI with no hook event gets its signs from its driver's own log, read into the same `SessionSign.Read`.
- Rows `phase-literals-outside-liveness` and `liveness-readers` hold both.
