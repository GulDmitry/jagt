## Why

Case H6 was red on two tracks: the desktop starter shipped auto-review off, and the server container had no `glab` shim on its PATH.

## What Changes

- A dry GitLab case turns `autoReview.enabled` on in the desktop starter.
- The stand's `jagt` service puts `<root>/bin` first on its PATH.
