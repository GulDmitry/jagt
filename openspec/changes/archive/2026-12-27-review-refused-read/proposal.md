## Why

A read refused for its credential was kept under the request's fingerprint, so every later poll returned the kept failure and never read again: a renewed credential left the code host's lost-reach mark until the request moved.

## What Changes

- `ReviewRound` keeps no read the host refused for its credential; the next poll reads again and the successful read ends the reach.
- The `review` requirement `An unchanged request is not read again by a poll` states it.
