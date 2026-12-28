## Why

The review key was taken from the fitted quote, so a same-size change inside a file the quote omits left the key unchanged and counted as already reviewed.

## What Changes

- The review key digests the whole diff, streamed from git, with the new file names.
- The own diff identifier reads git only up to the cap, and adds git's totals when the diff passes it.

## Capabilities

### Modified Capabilities

- `master`: a change anywhere in the diff, an omitted file included, moves the key that decides a change was already reviewed.
