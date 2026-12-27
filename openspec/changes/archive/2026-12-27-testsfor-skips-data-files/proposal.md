## Why

An untracked data file of 47 MB (a tool's index in the checkout) was read and split into words by every content scan of `testsFor`, so
`build-logic`'s own tests ran out of heap.

## What Changes

- A content scan of `testsFor` reads a file only up to 1 MiB; a larger file is data, never a test reference.
- Requirement `The test selection is derived, never listed` of `test-selection` states it.
