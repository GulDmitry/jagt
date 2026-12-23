## Why

The read-first guard searched whole session transcripts on every edit, so a dozen parallel agents kept the CPU near full.

## What Changes

- The guard reads only the editing session's own transcript and its agents' logs, and only the bytes added since its last check; the whole reads it found stay in an index under `$TMPDIR`.
- A case answers a repeat edit under a 500 MB transcript in under 100 ms.
