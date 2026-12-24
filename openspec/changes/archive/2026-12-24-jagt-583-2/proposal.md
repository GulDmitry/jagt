## Why

A task's status and whose move it is show on the board, not in herdr's sidebar. A human watching herdr has to switch to the board to learn which task waits on them.

## What Changes

- `YourMoveJob` reports each task's status label and owner to its herdr pane as the tokens `jagt_status` and `jagt_move`.
- The shipped config's agent row shows `$jagt_status` and `$jagt_move`.

## Capabilities

### Modified Capabilities

- `session-host`: a herdr task's state reaches the sidebar.
