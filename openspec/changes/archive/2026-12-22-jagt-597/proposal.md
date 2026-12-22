## Why

A session log row and a toast named no task, so a failed verb or sweep could not be traced to its card.

## What Changes

- A verb's result carries the key and alias of the task it acted on; a global command's result carries none.
- The toast and the session log row show them as a link to the board's `?task=` deep link, in a new tab.
- The log row keeps the task as a field of the row, never as text in its message.

## Capabilities

### New Capabilities

### Modified Capabilities

- `board`: a log row opens its task.
