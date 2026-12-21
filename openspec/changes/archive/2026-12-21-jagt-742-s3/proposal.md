## Why

A Master review that reads on past a dozen tool calls pays its cached input again each turn, and those calls are half the spend.

## What Changes

- The read gate answers the 12th tool call of a Master review with an instruction to make no more calls and answer from what it read, once.
- No session is resumed: the call keeps no transcript.

## Capabilities

### Modified Capabilities

- `master`: a Master review is told once to answer now after 12 tool calls.
