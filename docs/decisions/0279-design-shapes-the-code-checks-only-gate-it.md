# 0279 — Design shapes the code; fitness functions and linters only gate it

[← decisions](README.md) · on [0278](0278-one-aspect-one-linter-in-a-fixed-order.md),
[0209](0209-one-fitness-yml-declares-every-fitness-function-in-a-reserved-tree.md) · rule:
[`ARCHITECTURE.md`](../../ARCHITECTURE.md#the-kinds)

## Status

Decided 2026-12-05 by the owner; accepted with the commit sorting every `fitness.yml` row by it.

## Context

- Size and complexity rules ran in `fitness.yml` and in PMD alike; no rule said which check belongs where.
- A class split only to clear a finding keeps its tangled responsibilities under new names.

## Decision

- **Code is written decomposed the first time**: each type placed by `ARCHITECTURE.md`'s kinds, one responsibility,
  high cohesion, low coupling, no architecture rule broken.
- **A check is a gate, never the method**: a finding means the design was missed; it is fixed by decomposing along
  responsibilities, never by a mechanical split or a suppression.
- **A fitness function guards an architectural characteristic**: how parts relate (dependency direction, layers, doors,
  seams), an invariant only jagt holds, or a property of the build or the docs.
- **A property of one statement, method, class or file in one language is a linter's**: the compiler, PMD or
  Checkstyle, by 0278's chain.
- **A fitness function never rebuilds a rule a standard tool has**: such a row moves to that tool's rule.
- Every fitness function names the characteristic it protects and its decision, is deterministic and gates at zero
  or ratchets down.

## Consequences

- `cognitive-complexity` moves to PMD `CognitiveComplexity`; `class-lines` on Java to Checkstyle `FileLength`, a scan
  row keeping only the board's JavaScript.
- `collaborators-per-class` stays: it counts a component's constructor collaborators, jagt's own rule; PMD
  `CouplingBetweenObjects` counts referenced types, another aspect.
- PMD `GodClass`, `TooManyMethods`, `CyclomaticComplexity`, `NPathComplexity`, `ExcessiveImports`,
  `ExcessivePublicCount` and `CouplingBetweenObjects` run as linters.

## Rejected

- Size rules in `fitness.yml` because its scan reads every language: Java has tools that own them.

## Reopen when

- A characteristic needs a check neither a tool nor ArchUnit can express.
