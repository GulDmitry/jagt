# 0334 — A custom job is one declared headless call

[← decisions](README.md) · spec: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) · on
[0130](0130-every-third-party-is-a-configured-seam.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted by the owner 2026-12-05; lands with its code.

## Context

- The owner's recurring work, a tracker sweep first, runs by hand; jagt schedules only the jobs it ships, each by an interval.
- A scheduled model call that writes, or chooses its own steps, is an agent session in disguise:
  the spend, breaker and review gates do not hold it.

## Decision

- **A custom job is four keys in `jagt.yml`**: `id`, `cron` (Spring `CronExpression`, UTC), `prompt` (a file beside `jagt.yml`),
  `tools` (the MCP tools the call may use: the human's list of read-only ones, never checked by jagt). No logic, no scripting.
- **One run is one headless call** through the assistant seam (`RoutingAssistant.ownJob`, the one port whose prompt the caller
  builds, so `ports` stays 60): metered, under the spend ceiling and the circuit breaker, on the free route, never a model per job.
- **The answer is jagt's one shape**, `{summary, notify}`, constrained by `--json-schema`; the user defines no schema and no action map.
- **The summary shows in the job's row** (`JobFaults.reported`, kept in the run's own books, never in a component).
- **`notify` routes it as a point**. Nothing is written outside jagt, no task is opened: only the human opens one.
- **The built-in jobs keep their interval**: cron is for custom jobs alone.
- **`start-triggers` rises to 64**: the custom job is one more concrete `ScheduledJob` (0268), its cron tick the start work.

## Rejected

- A user-defined answer schema or action map: it is a second language to test and gate; reopen on a demand a fixed shape cannot meet.
- A model per job: the route's tier already decides cost.
- A full agent session per tick: its gates are the task's, not a job's.

## Reopen when

- A second custom job needs a write or a proposed task the human would approve.
- A second cron-started class beyond the custom job: the count then folds into one trigger, never a 65th.
