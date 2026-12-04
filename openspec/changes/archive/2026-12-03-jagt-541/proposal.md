## Why

A task session needing another project's code saw no `list_projects` (a root tool) and searched the disk for a clone;
asking for the repository needs a key it was never shown.

## What Changes

- The session's briefing lists the configured project keys it may ask for, keys only, and says asking is the way.
- `needsProject` takes a key that briefing lists; the tools a session sees stay unchanged.
