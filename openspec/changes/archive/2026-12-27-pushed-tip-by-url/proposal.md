## Why

A branch pushed by URL leaves no remote-tracking ref, so the pushed tip stayed blank, the task never landed `REVIEWED`
from `CI_POLLING`, and the sweep still said it waited for an approval.

## What Changes

- `BranchPosition.pushedTip` reads `git ls-remote` of the remote when the tracking ref is missing.
- A tip neither read names logs one WARN `pushed tip unread`; the sweep's sentence says `pushed tip unread`.
- Requirement `A pushed tip is read where the remote holds it` of `git` states it.
