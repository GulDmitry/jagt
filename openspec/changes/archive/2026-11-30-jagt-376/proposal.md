## Why

A pod's agent CLI signs in to a remote OAuth MCP server by a redirect to localhost inside the pod, which the person's browser cannot reach.

## What Changes

- The login window of the head's MCP mark takes the redirect URL the browser failed to load, typed whole as one line.

## Capabilities

### New Capabilities

### Modified Capabilities

- `server-environment`: a pod's OAuth MCP server signs in by the pasted redirect URL.
