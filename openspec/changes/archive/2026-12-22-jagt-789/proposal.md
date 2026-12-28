## Why

A session waited in an `until … sleep` loop for 23 hours. Only a contributor guard of jagt's own checkout refused it;
`ToolGate`, which every task session meets, did not.

## What Changes

- `ToolGate` refuses a shell loop (`until`, `while`, `for`) whose body sleeps, and `watch`.
- The refusal names the bounded forms: a background run whose exit wakes the session, or a call timeout.
- The session brief tells a session to wait once, never in a loop.

## Capabilities

### Modified Capabilities

- `guards`: `ToolGate` refuses a line that waits by polling.
