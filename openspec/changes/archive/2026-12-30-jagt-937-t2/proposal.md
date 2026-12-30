## Why

T2 missed its dry line `IN_PROGRESS by BOARD` when the scripted session reported done before the board's approval write: the step never entered the history.

## What Changes

- A dry line names a fact that holds in either order of the session's report and the board's write; T2 reads the plan gate.
- The record lists each task's plan gate.
