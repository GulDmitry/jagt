# 0331 — Telemetry is a seam that sends only what `jagt.yml` allow-lists

[← decisions](README.md) · spec: [`startup`](../../openspec/specs/startup/spec.md) · on
[0130](0130-every-third-party-is-a-configured-seam.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-24; accepted with the commit landing the port and its driver.

## Context

- A delivery pipeline asks for an error tracker or a collector to watch tasks without reading code or notes.
- Logging is a seam (`orchestrator.logging`), but a log line is free-form and local; no line is an allow-listed record for a third party.

## Decision

- **Telemetry is a seam** (0130): a port in `core/port`, one driver per vendor, `orchestrator.telemetry.kind`,
  `none` the default; `otlp` is the first driver.
- **OTLP/HTTP JSON logs**: one log record per task state change and per check run, the standard of the sphere (0180).
- **The endpoint and headers come from the OpenTelemetry environment variables**, never from `jagt.yml`: a header may hold a token.
- **`telemetry.fields` is the one gate**: a typed event holds the closed set (`taskId`, `ticketKey`, `project`, `state`, `check`, `result`,
  `durationMs`, `tokens`, `cost`) and the driver writes only the listed ones. No field is free text, so no code, note or name can enter.
- **Unset lists nothing**: an event then holds its name and time.
- **A field outside the set stops the start** when `TelemetryProperties` binds, naming `orchestrator.telemetry.fields`: no second startup check.
- **Ceilings raised by one** ([0176](0176-every-kind-has-a-ceiling.md)): `ports` 61 (`Telemetry`),
  `start-triggers` 61 (the relay's `StateWritten` listener).
- **A failed send is an optional seam's lost reach**: a row of the head mark (board spec), the task's work going on.

## Rejected

- A filter in each driver: two drivers, two copies of the allow-list; the event is built once, already filtered.
- The endpoint in `jagt.yml`: the file is committed beside projects and may hold a credential-bearing URL.
- Redacting free text before sending: a pattern misses; no free-text field exists to redact.
- A new board mark: an existing one gains a row.

## Reopen when

- A consumer needs a field outside the set, or a second signal (traces, metrics).
