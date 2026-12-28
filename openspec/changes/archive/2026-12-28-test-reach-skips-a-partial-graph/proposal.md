## Why

A run of some modules' tests without `:adapter:test` reported the `usecase` classes only adapter tests reach as unreached: the merged report read only the modules in the graph.

## What Changes

- The merged report, `testReachCheck` and `testCoverageCheck` run only when every measured module's `test` task is in the graph; otherwise each is skipped and names why.
- Scenario `Data left by an earlier run` of `fitness` states it.

## Impact

Requirement `The merged coverage report reads only the modules this build runs` of `fitness`.
