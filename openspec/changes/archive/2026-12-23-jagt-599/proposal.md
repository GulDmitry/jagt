## Why

The probe judged every MCP server the agent CLI lists, so an unused account connector needing a login marked the board's head.
`assistant.allowedTools`, a tool permission, stood in as the filter.

## What Changes

- The tracker and the code host seams each name the MCP server they read through: `tracker.mcpServer`, `codeHostMcpServer`.
- The required set is derived from the configured seams; only it can mark the board, naming the seam and the server.
- With nothing named, no server is judged in advance; a failed read shows its server and cause.
- `assistant.allowedTools` stays a tool permission, never read by the probe.
- Decision [0317](../../../docs/decisions/0317-an-mcp-server-is-named-on-its-seam.md).

## Capabilities

### New Capabilities

### Modified Capabilities

- `board`: the scenario "An unused MCP server is not a lost reach" gains three WHEN/THEN pairs: no mark for an unused server, a seam's named server marks, nothing named shows the read's server.

- `server-environment`: the probe judges the servers a seam names, naming the seam and the server; an unnamed server is no mark.

## Impact

`openspec/specs/board/spec.md`, `docs/rules/seams.md`, `docs/configuration.md`, `AGENTS.md`.
