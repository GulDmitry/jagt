## Why

Most requirements name no code, so `testsFor` could not name their section, and 22 specs sit at the page budget with no room for a `Governs:` line.

## What Changes

- `openspec/specs/governs.md` holds one row per capability and glob; `testsFor` prints the capability page for a changed path no requirement narrows.
- `SpecGovernsTest` checks the index globs match files and holds the count of main files no glob matches.
