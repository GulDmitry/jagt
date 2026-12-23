# 0321 — A scenario has an ID, and a test names the scenario it pins

[← decisions](README.md) · rule: [`testing`](../rules/testing.md) · spec: [`spec-changes`](../../openspec/specs/spec-changes/spec.md) · on
[0162](0162-a-check-holds-for-all-code.md), [0239](0239-bad-practice-ratchet.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-23.

## Context

- No check linked a spec scenario to the test that pins it; 7 of 102 `Uncaught` trailers since 2026-10-01 name `scenario-unpinned`.
- A reviewer reading the author's commit body can take the author's argument for evidence that a test exists.

## Decision

- A scenario's ID is `<capability>/<slug>`: the spec folder name, then the title lowercased, each run of characters outside `a-z0-9` one `-`.
- A test names a scenario it pins by one marker per kind of test:

| test | marker |
|------|--------|
| JUnit 5 | `@Tag("scenario:<id>")` on the class or method |
| a board test (`board/**/*.js`) | a line `// scenario: <id>` |
| a bats file, a role eval case | a line `# scenario: <id>` (a comment: no loader reads it) |

- `ScenarioTagsFitness` (row `scenario-tags-name-a-scenario`, max 0) fails a marker naming no scenario, naming the marker.
- `UnpinnedScenariosFitness` (row `unpinned-scenarios`) is a ratchet on the scenarios no marker names (0239): it only falls, and names each.
- `testsFor` runs every test holding a marker for a scenario of a change delta (`openspec/changes/**/specs/<capability>/spec.md`).
- The batch reviewer reads commit subjects and the diff, never a body.
  For each scenario the range adds or changes, it finds a test failing without it.
- The slug rule lives twice, in `ScenarioIds` of the root tests and `Scenarios` of `build-logic`: they share no module.
  Each has a test pinning one example.

## Rejected

- A marker on every test: a test of no scenario stays out of scope (the no-scenario layer).
- A custom annotation: JUnit's `@Tag` is the standard and its tag filters work.

## Reopen when

- The two slug rules differ, or a capability holds two scenarios of one title.
