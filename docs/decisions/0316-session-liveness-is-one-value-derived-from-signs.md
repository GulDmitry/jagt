# 0316 — Session liveness is one value derived from signs

[← decisions](README.md) · rule: [`session-host`](../../openspec/specs/session-host/spec.md) ·
on [0076](0076-the-turn-is-a-fact-on-the-task.md),
[0261](0261-a-read-carries-its-generation-and-every-fault-meets-every-step.md),
[0291](0291-every-fact-the-chart-reads-is-a-typed-observation.md)

## Status

Accepted 2026-12-23. Proposal 9 of the whole-project review (JAGT-850), register P3.

## Context

- Session liveness took about 80 fixes since 2026-10-01, the most of any concept; `AgentSessions` alone 22.
- Liveness is inferred from four sources: a hook event, the CLI's screen, its transcript and its window.
  Each reader weighs them its own way, so two readers disagree about one session.
- Read 2026-12-23: 15 `usecase` classes read a screen, a transcript, a session log or a window.
- A sign of an ended session can land on the one that replaced it.
- The spec has no requirement saying what makes a session alive.

## Decision

- **A session's phase is one pure function**, `flow/session/Liveness.phase(session, now, policy)`, of the signs
  stored on the task. Nothing else names a phase; nothing stores one.
- **A sign is a typed event** (`SessionSign`) written by the reducer alone: work started, a tool used, a call, a
  halt, a window gone.
  - The hooks of the CLI send signs. A CLI with no hook event gets them from its driver, behind one role of
    `AgentRuntime`: the driver reads its own log and emits the same signs.
  - A screen or a transcript is read for a human and for a debug read, never to decide liveness.
- **A sign carries the session's generation** beside the read's (0261): the reducer drops a sign of a session that
  has been replaced.
- **Hard check**, three parts:
  - property `phase-is-a-function-of-signs` under the model checker: one sequence of signs gives one phase under
    any interleaving of stale signs, and across a restart.
  - row `phase-literals-outside-liveness`: a scan of `SessionPhase.<VALUE>` in main outside `flow/session`, a
    ratchet at 0 since 2026-12-25; the chart's edges come from `SessionPhase.after`.
  - row `liveness-readers`: a main class outside `flow/session` and the drivers that reads a screen, a transcript
    or a window and names a phase; a ratchet at today's count falling to 0.
- The session region of the chart and its signs keep their stored form; no `state.json` field moves.
- Cost: one function, one driver role, the readers moved; one day in four steps.

## Rejected

- A vote among the four sources: the weights are the defect.
- A heartbeat the session must send: a tokenless or silent CLI cannot, and a model would have to remember it.
- Screen reading kept as the fallback in the use cases: the second reader returns with it.

## Reopen when

- A liveness fix lands after the rows are 0, or a CLI offers neither a hook nor a log its driver can read.
