## Why

A sandboxed session reached every host and could ask to run any command outside the sandbox, with no way to lock either down.

## What Changes

- `agent.sandbox.allowedDomains` lists the hosts a session reaches; unset, every host.
- `agent.sandbox.outsideAllowed` and `agent.sandbox.weakNetwork` default on; off, each closes its door.
- Claude's driver writes the three into its sandbox settings; the starter file holds a locked-down example.
