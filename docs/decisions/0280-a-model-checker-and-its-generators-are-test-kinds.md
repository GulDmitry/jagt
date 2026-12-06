# 0280 — A model checker and its generators are test kinds

[← decisions](README.md) · rule: [`testing`](../rules/testing.md) · amends [0163](0163-a-test-shares-a-builder-a-fake-or-a-scanner.md)

## Status

Accepted 2026-12-06.

## Context

- PMD's method and import counts (0278) split the flow package's model checkers, once nested in their property
  class, into top-level types that are neither a builder, a fake nor a scanner.

## Decision

- A model checker's parts (its world, moves, explorer and run) are `<Thing>Model` top-level types in a test set.
- A set of jqwik generators shared by several property classes is `<Thing>Arbitraries`.
- A class named `<Thing>Properties` holds jqwik properties or examples; `RootKindsFitness` checks the names.

## Rejected

- Nesting them back in one property class: PMD's import count fails that file.
