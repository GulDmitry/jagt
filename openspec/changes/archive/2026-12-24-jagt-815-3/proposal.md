## Why

Collected items prove nothing until they are kept under a class and counted. The role keeps each item under a class
in a ledger and names the classes past the threshold, with the home that would have stopped each.

## What Changes

- Each collected item is kept under a class in an append-only ledger, one file per class.
- A class past the threshold, or of the kind `security` or `data`, is a cluster; each cluster gets the first home the mapping holds a row for.
- The proof by replay and the request itself stay with the next step: the proposal's change exists only in its checkout.

## Capabilities

### Modified Capabilities
- `refine`: classes, clusters and homes.

## Impact

`job/refine`, `job/refine/proposal`. A model names no class yet: a class is its source and the first words of its subject.
