## Why

Closing a herdr tab that is already gone logs WARN `herdr tab close failed` with `cause=tab_not_found`, though an absent tab is the close's own goal.

## What Changes

- A `tab_not_found` refusal of `tab.close` counts as closed with no warning; every other refusal still warns.

## Capabilities

### Modified Capabilities

- `session-host`: closing an absent tab is a quiet success.
