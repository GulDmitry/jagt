## Why

Every review round relayed after a hand-back started the session fresh, replacing a live idle
session and rewriting its whole cached context on each sweep.

## What Changes

- A review round relayed to a session alive and idle within its cache lifetime is typed into that
  session.
- A round starts a fresh session only when the session is gone, past its context limit or past its
  cache lifetime.

## Capabilities

### Modified Capabilities

- `review`: a round relayed after a hand-back keeps a live idle session.
