## Why

A runtime whose sessions never lose their cache would still show a cache line, since `coldAt` ignored what the runtime says.

## What Changes

- `coldAt` asks the runtime's transcript role whether its cache expires; where it does not, there is no cache line.
## Capabilities

### Modified Capabilities

- `cold-prompts`: the cache line also needs a runtime whose cache expires.
