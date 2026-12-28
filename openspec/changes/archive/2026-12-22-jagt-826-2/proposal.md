## Why

A review against the official OpenSpec 2.4.2 docs found three gaps: main specs edited without their change, a hand-back
that accepts a change with no proposal, and an archive refusal that drops the CLI's diagnostic code and fix.

## What Changes

- A commit editing a spec body without its archived change fails a rule test.
- The hand-back needs `proposal.md` and relays the archive's diagnostic code and fix.
- The brief names the change `<key>-<slug>`.

## Capabilities

### Modified Capabilities

- `spec-changes`: the hand-back requirement, and a requirement that a spec changes only by its change.

## Impact

`OpenSpec`, a new `ArchiveReport`, `SpecEditCommits`, the session brief.
