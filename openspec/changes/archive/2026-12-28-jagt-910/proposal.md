## Why

`testsFor` left out a root rule test or an e2e flow a change touched three times, each found late; the real-repo model pinned only the unreached paths and the importing tests.

## What Changes

- `TestsForCoverageTest` fails naming each root rule test a main class under its path literal leaves out.
- `TestsForCoverageTest` fails naming each e2e suite a main class it names leaves out of `:e2eTest`.
