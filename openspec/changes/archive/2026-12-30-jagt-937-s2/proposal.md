## Why

The dry real-work run missed every `end:` line without failing, so a release passed with tasks stopping on the first real-work day.

## What Changes

- A case names its `dry` end line and may carry `red`, the task that closes it.
- `:stand:realWorkRun -Pdry` exits non-zero on a miss, naming the case and its observed status.
- An expected-red case that misses is reported only; one that passes fails the run.
