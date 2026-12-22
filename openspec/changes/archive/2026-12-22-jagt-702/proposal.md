## Why

The board read the browser's clock in many files with no seam, so the rule that no code reads the machine's clock had no
check there and a test could not fix the time.

## What Changes

- One board module, `core/clock.js`, exports `now()`; every board source reads the time through it.
- A fitness row fails any other `Date.now()` or argument-less `new Date()` under `board/` outside `board/vendor`.
- A board test fixes the clock instead of reading it.

## Capabilities

### Modified Capabilities

- `platform`: the board reads the time through one module.
