## Why

An agent read whole spec pages to find the few requirements its change touches, and nothing checked a link from code to spec.

## What Changes

- A requirement may end its text with `Governs:` and the path globs it governs; `testsFor` prints each requirement whose glob matches a changed path as `read: openspec/specs/<name>/spec.md#<title>`.
- `SpecGovernsTest` fails when a `Governs:` glob matches no file.
- The engineering capability carries the first `Governs:` lines. The read-first guard is unchanged: it still wants whole reads of the docs a path-scoped rule names.
