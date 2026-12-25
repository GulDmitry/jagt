# 0354 — The test selection is derived from the build and the tests

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md) · on
[0304](0304-a-gate-red-is-closed-in-the-commit-that-made-it.md), [0162](0162-a-check-holds-for-all-code.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-25 for register row P12, awaiting the owner's acceptance.
Replaces the first line of 0304's decision ("`testsFor` derives the fitness blocks from the rows").

## Context

- 52 fixes of 30 days sit in register row P12; 11 of them were a gate that missed a changed file.
- `testsFor` kept a hand list for each of: the modules and their dependents, the source sets, the rule tests of a path kind
  (documents, scripts, workflows, roles, lock files), the included builds and the board.
- A new source set (`roleReadEval` was never listed), fixture or wiring ran no test, and nothing said so.

## Decision

- **The build is the source.** Modules and dependents come from `settings.gradle` and each `build.gradle`; source sets from
  `src/<set>/java`; included builds from `settings.gradle`; a build is the plugin build when its `build.gradle` declares `gradlePlugin`.
- **A test declares what it reads in its own text.** A path literal (`Path.of`, a string naming an existing path), and those of the
  helpers it names, make a change under that path run it. A broad root (the repository, a module) counts only with a suffix literal.
  A test that lists the tracked files is run by a path its regex literals match; a changed test helper runs the suites reaching it.
- **A main class runs the tests that import it or name it from its package**, and its module's whole test task.
  A file beside a module's `build.gradle` (its lock file) compiles and tests that module.
- **No path kind is listed.** `TestsForCoverageTest` fails on a tracked path no suite reaches and on a test that imports a changed
  main class but is not selected; `unreached-paths.txt` lists the paths no suite should reach, each with its reason.

- **The requirement is the capability `test-selection`**, `engineering` holding its 200 lines already: `spec-capabilities` rises 62 to 63.

## Rejected

- A dynamic trace of the files each test opens: it needs a run of every test, and the edit loop is the cheap step.
- Gradle's task graph as the source: `testsFor` prints lines before any run and works on a tree that does not build.

## Reopen when

- A gate-miss fix lands that the derived selection did not reach, or `unreached-paths.txt` passes 30 rows.
