## Why

Twelve e2e flow cases stayed red on `release` for days: changes to the sweep, the round read and the report replies named no flow,
since a flow drives the task chart through HTTP and MCP and names none of its classes.

## What Changes

- A task marked `ext.testsForByName` may list `ext.testsForCrossing`: a path prefix and the suffix of the suites crossing it.
- `e2eTest` lists `core/src/main/java/dev/jagt/orchestrator/flow/` with `FlowTest`: a change there prints every flow.

## Capabilities

- test-selection
