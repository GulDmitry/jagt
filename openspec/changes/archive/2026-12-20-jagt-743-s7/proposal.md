## Why

A request with 173 unresolved threads made the model sweep read threads through MCP pages: 8 turns could not hold them, the sweep ended unreadable at about 1M cached tokens a call, and one sweep paid three such calls.

## What Changes

- The code host's driver reads the unresolved threads (`CodeHost.openThreads`): the 20 oldest with their text, their total, the note ids; the model sweep reads no thread.
- A review read that came back with nothing is not asked again; it ran to its turn cap or timeout and the same question costs the same.

## Capabilities

### Modified Capabilities

- `unattended-work`: the thread cap belongs to the host's read, not the model's.
- `review`: the note ids come from `CodeHost.openThreads`.
