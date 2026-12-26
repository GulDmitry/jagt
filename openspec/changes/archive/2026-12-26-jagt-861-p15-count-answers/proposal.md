## Why

`port-reads-typed` counted only `Optional`, boolean and collection answers, so a port read answering `Answer` (empty facts for a failed read) stayed uncounted and could not fall.

## What Changes

- `port-reads-typed` counts a port method answering `Answer` too, except the writes and the model judgements its class lists; the ratchet is the honest count, 36.
- `ReviewDraftsTest` pins that a repo with no project, no request or a blank request address asks the host nothing for resolved notes.

## Capabilities

### Modified Capabilities

- `principles`: a port read answering `Answer` is counted by `port-reads-typed`.
