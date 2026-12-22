## Why

`stageJar` deletes the `jagt-run.jar` link and creates it again; a watch tick in that window finds no link and reports the running jar as corrupt though its resolved file is untouched.

## What Changes

- A missing link whose watched resolved file is unchanged is quiet; the next tick reads again.
- A resolved file that changed or vanished stays the corrupt ERROR.

## Capabilities

### Modified Capabilities

- `supervisor`: a staged jar link missing for a moment is not a corrupt running jar.
