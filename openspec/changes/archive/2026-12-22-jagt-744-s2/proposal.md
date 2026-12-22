## Why

A debug read or a task listing that returns what a long task accumulated costs tokens linear in its age.

## What Changes

- `read_record`, `read_screen` and the thread dump keep an answer within a character cap, naming what they cut.
- `list_tasks` cuts a title at 200 and a message at 500 characters.

## Capabilities

### Modified Capabilities

- `debug-reads`: a new requirement holds the character caps.

### New Capabilities

None.
