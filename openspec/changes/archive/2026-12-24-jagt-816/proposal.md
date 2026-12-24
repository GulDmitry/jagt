## Why

A delivery pipeline needs an error tracker or an OTLP collector to watch jagt's tasks without reading code or notes.

## What Changes

- `startup` gains a telemetry seam: `orchestrator.telemetry.kind` (`none` default, `otlp`), the endpoint from the
  environment, the fields from an allow-list in `jagt.yml`.
- One event leaves per task state change and per check run, carrying only allow-listed fields; never free text, code, notes or names.
