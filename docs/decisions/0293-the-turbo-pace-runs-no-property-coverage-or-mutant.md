# 0293 — The turbo pace runs no property, coverage or mutant

[← decisions](README.md) · rule: [`testing`](../rules/testing.md) · amends [0125](0125-mutants-are-judged-on-the-diff-at-each-commit.md), [0139](0139-every-suite-ends-within-one-ceiling.md), [0181](0181-every-module-keeps-80-percent-line-coverage.md)

## Status

Accepted 2026-12-22, owner's choice.

## Context

- A local run at the turbo pace holds four Gradle runs at once; the jqwik properties, the JaCoCo agent and report and `pitestDiff` are what ran longest in each.
- A `--tests` filter bound to `test` alone, so its finalizer `propertyTest` ran every property after the named class (past 15 minutes in `:usecase`).

## Decision

- A `--tests` run never runs `propertyTest`; the plugin `jagt.property-tests` holds the wiring for `:core` and `:usecase`.
- `-Pquick` (`QuickRun`) is set by `gradle-slot.sh` under `GRADLE_PACE=turbo`. It turns off `propertyTest`, the JaCoCo agent and report, and `pitestDiff`.
- A module whose test ran without the agent is left out of the merged coverage report, so the coverage and reach rows skip.
- Compile with its warnings, Checkstyle, PMD, the touched modules' unit tests and the fitness rule tests still run.
- The normal pace and the release gate run everything as before.

## Rejected

- A coverage flag only the release request's CI passes: the owner kept today's chain at the normal pace.

## Reopen when

- A defect the properties, the floors or the mutants catch reaches a release because the turbo pace skipped them.
