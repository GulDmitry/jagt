## Why

The kept ticket text is a model's copy, never byte-stable, so a re-read of an unchanged ticket could reword it and move the review key.

## What Changes

- The ticket read also returns a fingerprint the model copies from the tracker: the comment ids in order, then the description's last-modified timestamp.
- A re-read with an equal non-empty fingerprint keeps the kept text and the review key; an empty one replaces the text.

## Capabilities

### Modified Capabilities

- `unattended-work`: the tracker jobs' scenario says an unchanged ticket keeps its text.
