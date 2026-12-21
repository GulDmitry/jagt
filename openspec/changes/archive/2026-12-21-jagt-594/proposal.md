## Why

An expired, revoked or rejected credential of a third-party service stops a card the human must lift: an expired
code-host token stopped a shipping card twice, a rejected package-registry token failed a verify probe twice and stopped
a task as `UNCHANGED_FAILURE` although the session listed the check unverified.

## What Changes

- A read through a seam failing on a rejected credential raises the board's one lost-reach mark for that seam, standing
  until a read through that seam succeeds.
- Each seam's port states whether the cycle needs it. A needed seam (code host, agent) holds every step needing it; the
  card says it waits on the reach and no card stops. Any other seam only shows the mark.
- The mark counts the lost reaches; its hover lists project, seam, host, cause and fix; a credential read from an
  environment variable names the variable and says a restart applies the renewed value.
- A verify probe failing on a package-registry rejection is listed unverified and never stops the task.
- The Master reads the same rows plus the tasks each holds.

## Capabilities

### Modified Capabilities

- `board`: the head's lost-reach mark counts rows, lists them in its hover and clears row by row.
- `attention`: a lost reach holds the steps needing its seam and stops no task.
