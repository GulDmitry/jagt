## Why

jagt's OpenSpec use drifted from the official docs (2.4.2): a stale CLI pin, a retired command name, and a delta
archive refuses that the hand-back let through.

## What Changes

- A minimum CLI version, 2.4.2, is checked; an older CLI is refused naming the install.
- The hand-back tries the archive on a copy, so a last-requirement removal without `retire_capabilities: true` is refused.
- The no-change refusal names `skip_specs: true` first; the brief says a session never archives.

## Capabilities

### Modified Capabilities

- `spec-changes`: the hand-back refusals, the CLI version, and the session's part in the change.
