## Why

A task opened from a file tracker kept the item's `file://` link as its ticket URL, yet only a bare key was answered from the file: the Master's read of the link went to a headless model that has no file reader and failed. The session was told to read the item via an issue-tracker MCP that a file tracker lacks, so it saw the title alone and asked what to change.

## What Changes

- `FileTrackerAssistant` answers the link `file://<tracker.file>#<key>` as it answers the key.
- `TrackerWorkflow.detailsHint` tells a session how to read the item's text; the file workflow puts the item's text in the instructions.
