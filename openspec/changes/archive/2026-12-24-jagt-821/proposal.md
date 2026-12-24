## Why

A companion repository holding test flows and its own tooling specs owes a change for every flow-only edit, two files of noise per task.

## What Changes

- `projects.<p>.specs.covers` lists globs of the repository's paths its specs describe; unset, every path.
- The hand-back gate and the ship's fold skip a spec home whose repository's diff touches no covered path.
- A covered path, or a diff jagt cannot read, gates as before.
