## Why

A verification run died in its build tool's own exception, no test failing. jagt relayed it as the code's failure,
the session changed nothing, and the repeat stopped the task on `UNCHANGED_FAILURE`.

## What Changes

- A verify command or probe failing on the build tool's own exception, no test failed, is run once more and not relayed.
- A second such failure lists the check unverified, naming the tool error, and hands the task to the human.

## Capabilities

### New Capabilities

### Modified Capabilities

- `acceptance-probes`: a build tool's crash is no verdict on the code.
