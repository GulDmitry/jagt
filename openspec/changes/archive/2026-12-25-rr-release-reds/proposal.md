## Why

Four rule tests went red on `release`: a spec requirement over 500 characters (`SpecsValidTest`), a spec symbol no class holds (`SpecSymbolsTest`),
a principle the principles page did not link (`PrinciplesPageTest`), and a state-0.23 fixture whose stored `UNDELIVERED` stop now loads as `SILENT`.

## What Changes

- `guards`: the shell-write requirement splits in two; how a write is read moves to its own requirement.
- `runtime`: the scenario names `ProcessBuilder.environment` by a phrase no symbol check reads as a missing class.
- `docs/principles.md` links the requirement `A port read answers a Reading`.
- `StateServiceCompatibilityTest` expects the 0.23 fixture's `UNDELIVERED` stop as `SILENT`, as `infra-wait` states.
