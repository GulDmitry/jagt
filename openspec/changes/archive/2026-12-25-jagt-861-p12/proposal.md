## Why

`testsFor` kept its own lists: the modules and their dependents, the source sets, the rule tests a path kind runs, the included builds.
A new source set, fixture or wiring the lists missed ran no test, and 11 of the 52 gate-miss fixes of 30 days landed after the first build of register row P12.

## What Changes

- `testsFor` reads the modules and their dependents from `settings.gradle` and each `build.gradle`, the source sets from `src/<set>/java`,
  the included builds from `settings.gradle`, and the tests a path reaches from the tests' own path literals and the classes they name.
- A rule test (`TestsForCoverageTest`) fails on a tracked path no suite reaches and on a test that imports a changed main class but is not selected.
- The task prints `tests-for: no suite reaches <path>` for such a path.
