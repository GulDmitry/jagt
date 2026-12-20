## Why

A diff past the quote cap was quoted as nothing, so on a large task every panel role reviewed blind; the whole git output was also read into memory first.

## What Changes

- A diff past the cap is quoted as each repository's totals, the whole file diffs that fit its share, and an `omitted:` line.
- Files keep git's path order: it is stable between rounds and needs no extra read, where commit order cannot be known for uncommitted work.
- The git read stops at the cap.
- Three scenarios of the same spec each fold to one line, so the spec keeps its page budget.

## Capabilities

### Modified Capabilities

- `master`: the diff a round quotes is never blank.
