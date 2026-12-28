## Why

The review fence allowed `git -C <dir>` and refused a writing verb only as a leading word, so `git -C <dir> push` ran; no rule refused a shell output redirect, so a read wrote a file.

## What Changes

- Every writing git refusal gains its `git -C <dir>` twin.
- A shell output redirect into a file is refused.

## Capabilities

### Modified Capabilities

- `agent-seams`: the review fence refuses a writing verb behind `git -C` and a shell redirect into a file, and keeps a `git -C` read.
