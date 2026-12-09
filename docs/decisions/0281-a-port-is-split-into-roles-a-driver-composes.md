# 0281 — A port is split into roles; a driver composes them

[← decisions](README.md) · on [0278](0278-one-aspect-one-linter-in-a-fixed-order.md),
[0279](0279-design-shapes-the-code-checks-only-gate-it.md) · rule: [`seams`](../rules/seams.md)

## Status

Accepted 2026-12-09.

## Context

- `AgentRuntime` declares 35 methods, and `AbstractAgentRuntime` templates `provisionWorktree` for every agent:
  a caller depends on all of a port, a driver inherits what it does not support.
- PMD's method limit counts private methods; a type past it is split by responsibility (0279).

## Decision

- A port is split into **roles**: interfaces of at most 10 methods each, private ones counted.
- A driver implements only the roles it supports, **by composition**: one class per role, no inheritance chain.
- A caller depends on the role it uses, never on the whole port.
- An unsupported role is a do-nothing bean, supplied by `@ConditionalOnMissingBean`
  (precedent: `NoSessionLogConfiguration`).
- `methods-per-port` and `methods-per-protocol-type` (`declared-methods`) gate the widest type at today's measure;
  the `ports` row may grow to 68 under this decision as roles replace `AgentRuntime`, `SessionHost` and `Layout`.

## Rejected

- An abstract base class templating the shared steps: it chains every driver to one shape.
