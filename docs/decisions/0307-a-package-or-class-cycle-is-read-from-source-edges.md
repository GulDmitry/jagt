# 0307 — A package or class cycle is read from source edges and only falls

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md) · on [0162](0162-a-check-holds-for-all-code.md),
[0176](0176-every-kind-has-a-ceiling.md), [0262](0262-the-model-check-finds-cycles-with-jgrapht.md)

## Status

Accepted 2026-12-23. Raises `dependency-lines-in-build-gradle` from 99 to 100 (0176 asks a record for a raise): the root test set takes JGraphT.

## Context

- `RingsFitness.freeOfCycles` slices the top-level rings on bytecode: it sees no cycle below a ring, and javac inlines a constant, so
  an import used only for one leaves no edge (`config.home.InstalledJar` to `service.release.Versions`).
- Read from source on 2026-12-23, `core` holds 4 package cycles and 7 class cycles, `usecase` 4 and 14
  (architecture register P11, defect analysis of 2026-12-22).
- A parent package that sees its children is ordinary composition; a cycle needs the child to see the parent too.

## Decision

- A package is a node of its own, never merged with its children. A parent may see its children; a child never sees its parent.
- `SourceTypeGraph` reads the main sources of every module (a check holds for all code, 0162): imports (a static import included), qualified names and
  names of types in the same or a wildcard-imported package, with comments and string literals blanked.
- `package-cycles` and `class-cycles` count each strongly connected group of two or more nodes (`CycleGroups`, JGraphT).
- Both rows are ratchets at today's count: 12 packages, 37 classes (measured 2026-12-23). The floor only falls; a new cycle fails the build naming it.
- The `TaskState` cycles fall with its per-region split; the rows reach 0 after it.

## Rejected

- Bytecode edges: they lose an inlined constant.
- Merging a child into its parent: it hides the cycles below a top-level ring.
- A cycle search of our own: 0262 already takes the standard library.

## Reopen when

- A module outside the root build (`build-logic`, `fitness`) is brought in: a record names the new counts.
