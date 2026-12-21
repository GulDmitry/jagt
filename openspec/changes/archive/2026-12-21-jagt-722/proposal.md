## Why

A full build went red on PMD in three modules because `testsFor` linted with Checkstyle only.

## What Changes

- `testsFor` lists `pmdMain`, `pmdTest` and the PMD task of each other touched source set beside Checkstyle.

## Capabilities

### Modified Capabilities

- `engineering`: PMD runs on every source set a change touches.
