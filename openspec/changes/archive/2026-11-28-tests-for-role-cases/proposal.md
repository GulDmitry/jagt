## Why

A new master eval case left `MasterCasesTest`'s case count red past the batch gate: `testsFor` named no test loading the cases.

## What Changes

- A change to a role's eval case also names the root tests that load role cases.

## Capabilities

### New Capabilities

### Modified Capabilities

- `judgement-resilience`: `testsFor` names the case-loading tests for an eval case change.
