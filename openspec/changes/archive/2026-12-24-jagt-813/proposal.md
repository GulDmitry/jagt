## Why

A delivery pipeline reads a request's origin, size, first-pass review and stop reason from its labels, which jagt never set.

## What Changes

- `projects.<p>.requestLabels` maps `opened`, `merged` and `stopped.<trigger>` to label names, empty by default; jagt ships none.
- `github` and `gitlab` set them: at creation for `opened`, by a later label call for the other two; an event naming none costs no call.
- `merged` counts only where no round asked a change; a pause sets none.
- An unasked code-host write, named in decision 0326.
