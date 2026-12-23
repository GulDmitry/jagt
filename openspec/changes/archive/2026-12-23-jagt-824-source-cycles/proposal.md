## Why

Bytecode slices see no cycle below a top-level ring, and an inlined constant leaves no edge; `core` and `usecase` hold cycles no rule counts.

## What Changes

- `package-cycles` and `class-cycles` count each cycle group read from source imports and names, as ratchets at 8 and 21 that only fall.

## Capabilities

### Modified Capabilities

- `engineering`: layers point one way down to the package and the class.
