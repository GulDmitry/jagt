# 0297 — A picture is checked by Mermaid's own parser

[← decisions](README.md) · rule: [`session-brief`](../../openspec/specs/session-brief/spec.md) ·
on [0130](0130-every-third-party-is-a-configured-seam.md)

## Status

Accepted 2026-12-22.

## Context

- A `task_visual.md` reached `PLAN_PENDING` with a `;` in a sequence-diagram label.
- `;` ends a Mermaid statement, so the Artifacts tab showed a parse error.
- The brief's prose rule against `;` did not stop it.

## Decision

- **A plan hand-back answering `visualize` yes is refused** while a `mermaid` fence of `task_visual.md` fails the parser (`DiagramCheck`).
- **Mermaid's own parser**, not a hand-written lint: it accepts and rejects what the board renders.
- **GraalJS in the JVM** runs the bundle the board serves; a node binary is not one jagt can assume installed.
- **Native access** comes from the jar manifest, the launch staying flagless (0039); the test JVM also allows `sun.misc.Unsafe`.
- **One bundle, one version** for the board and the check.
- **Ceiling** (0176): `ports` 59 (`DiagramCheck`).
- **`orchestrator.agent.visualize.diagramCheck`**: `mermaid` (default) or `none`.
- **A parser that cannot run is the board's mark** (0130), never a refused report.

## Rejected

- A regex lint of labels: it grows toward a second parser and drifts from the board's version.
- A node subprocess: not installed on every host.

## Reopen when

- The board's bundle stops evaluating without a DOM.
- The launch can carry a flag: `--sun-misc-unsafe-memory-access=allow` then silences the JDK's one-time Truffle warning.
- GraalJS costs more per check than a plan hand-back can wait.
