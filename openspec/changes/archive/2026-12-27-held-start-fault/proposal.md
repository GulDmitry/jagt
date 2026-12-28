## Why

`HeldStarts` always resumed the oldest waiting start. One whose late run threw an I/O failure, or whose interrupted record could not be written, stayed first and every later held start never ran.

## What Changes

- `HeldStartResume` handles an unchecked I/O failure of a start and of its record write; `HeldStarts` goes on to the next waiting start after a fault.
- The `shutdown` requirement `A held start that faults leaves the next its turn` states it.
