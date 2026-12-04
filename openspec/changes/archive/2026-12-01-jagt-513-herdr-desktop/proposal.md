## Why
The desktop starter runs agent sessions in herdr; a herdr speaking another API protocol breaks sessions at runtime, not at start.

## What Changes
- `jagt.desktop.yml.dist` sets `multiplexer: herdr`.
- The herdr startup check runs `herdr api schema --json` and refuses a `protocol` other than 22.
