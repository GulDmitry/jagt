## Why

The report tool offered every reportable status and outcome whatever the open step took, so a session learnt the allowed replies only from a refusal. The set is known when tools are listed, so the listing carries it.

## What Changes

- `Schema.narrowing` copies a schema with a choice cut to the values given, never widened.
- `McpToolRegistry.tool` takes a schema rendered for the caller; a `Schema` is itself the form that gives every caller the same. `ToolCatalog.list` renders it per caller.
- `AgentStatusMessage.schemaFor` narrows `status` and `outcome` to the open step's allowed replies; `StatusTools` hands it `OwnStatusReports.allowed` for a session and the full schema for the Master.

## Capabilities

### Modified Capabilities

- `protocol`: the report tool's choices are the replies the caller's open step takes.
