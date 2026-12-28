## Why

`testsFor` selects the tests a changed main class reaches, and `TestsForCoverageTest` pins it. A changed test source or shared test class (a `testFixtures` class, a builder, a fake, a `*WorldModel`) had no such pin.

## What Changes

- `TestsForCoverageTest` fails when a changed test source or shared test class leaves out a test that is it, imports it or names it.
- The `test-selection` spec states that scenario.
