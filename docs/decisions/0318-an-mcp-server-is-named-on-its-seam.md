# 0318 — An MCP server jagt needs is named on the seam that reads through it

[← decisions](README.md) · rule: [`seams`](../rules/seams.md) · on [0130](0130-every-third-party-is-a-configured-seam.md),
[0003](0003-tracker-and-code-host-are-read-through-the-agents-own-mcp.md)

## Status

Proposed 2026-12-19; accepted with the commit landing the keys and the probe.

## Context

- An agent CLI lists every connector of the account, most of them unused by jagt.
- `McpHealth` judged every listed server: one unused connector needing a login marked the board's head and held reads.
- `assistant.allowedTools` was made the filter as a stopgap. It is a tool permission, not a statement of what jagt needs.
- The set jagt cannot work without is already fixed by its seams: the tracker and the code host read through MCP.

## Decision

- **A seam that reads through MCP names its server**: `tracker.mcpServer` and `codeHostMcpServer`, blank by default.
- **The value is the exact name the active CLI lists**, case-sensitive: no `mcp__` prefix, no glob.
- **It is independent of the code host driver**: the driver reads the pipeline, the server serves the session's own work.
- **The required set is derived from the configured seams**, one entry per seam naming a server, never a list of its own.
- **`McpHealth` judges only that set.** A required server needing a login, failed, absent from the CLI's list or
  disabled is that seam's lost reach: one mark naming the seam and the server, its work held.
- **A server no seam names is never a lost reach.**
- **With nothing named, no server is judged in advance**: no `claude mcp list` runs and no mark stands.
  A failed read names the server it failed on, shown on that read, with its cause.
- **A runtime without an `McpHealth` driver judges none**: the verdict is `NoneNamed`.
  Each seam's name is read against the active runtime's own server list, so a switched CLI needs its names set again.
- `assistant.allowedTools` stays a tool permission and is never read by the probe.

## Rejected

- A flat list of required servers: a second copy of what the seams already say.
- `assistant.allowedTools` as the filter: a permission standing in for a need; it names tools, not seams,
  and hides the seam a lost server belongs to.
- Judging every listed server: a connector jagt never uses marks the board.

## Reopen when

- A CLI lists a server under a name that changes between reads.
- A seam reads through more than one server.
