## Why

A headless read started before an account connector finished connecting saw no tools from it, so the read failed as if the server were down.

## What Changes

- A headless read waits for its MCP servers to connect before it runs.

## Capabilities

### New Capabilities

### Modified Capabilities

- `board`: a connector still connecting is not a lost reach.
