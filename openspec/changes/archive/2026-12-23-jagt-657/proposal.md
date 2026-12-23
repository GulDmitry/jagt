## Why

A task holding several requests read every one of them, merged ones included: a request merged by hand, unapproved, blocked APPROVED; its rebased worktree
read as unshipped work and held CI_POLLING; its deleted branch blanked the pushed tip; deploy named it.

## What Changes

- New git requirement "Each request is a track of its own": a finished track leaves the round, the pushed tips and the deploy targets, and holds the tick only for work beyond its target.
- `DEPLOY` is offered only while an open request names a deploy branch (`Reach.undeployable`); `ship` opens a new request for a merged track holding new work.
- Blank lines between scenarios of four git requirements are dropped to keep the page within its budget; no text of theirs changes.
