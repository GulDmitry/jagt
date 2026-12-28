# 0293 — The turbo pace runs no property, coverage or mutant

[← decisions](README.md) · rule: [`testing`](../rules/testing.md)

## Status

Accepted 2026-12-22, owner's choice. Amends 0125, 0139, 0181.

## Context

- The turbo pace holds four Gradle runs at once.
- The jqwik properties, the JaCoCo agent and report and `pitestDiff` ran longest in each.
- A `--tests` filter bound to `test` alone, so its finalizer `propertyTest` ran every property after the named class (past 15 minutes in `:usecase`).

## Decision

- A `--tests` run never runs `propertyTest`; the plugin `jagt.property-tests` holds the wiring for `:core` and `:usecase`.
- `gradle-slot.sh` sets `-Pquick` (`QuickRun`) under `GRADLE_PACE=turbo`.
- It turns off `propertyTest`, the JaCoCo agent and report, and `pitestDiff`.
- A module whose test ran without the agent is left out of the merged coverage report, so the coverage and reach rows skip.
- Compile with its warnings, Checkstyle, PMD, the touched modules' unit tests and the fitness rule tests still run.
- The normal pace and the release gate run everything as before.

## Rejected

- A coverage flag only the release request's CI passes: the owner kept today's chain at the normal pace.

## Reopen when

- A defect the properties, the floors or the mutants catch reaches a release because the turbo pace skipped them.
