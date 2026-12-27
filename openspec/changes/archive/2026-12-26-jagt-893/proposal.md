## Why

`pitestDiff` narrowed `targetTests` to test classes named after the mutated class, so a class tested through another class's test showed false survivors.

## What Changes

- `test-gates` gains the scenario that `pitestDiff` keeps every `dev.jagt.*` test and lets pitest's coverage analysis pick each mutant's tests.
