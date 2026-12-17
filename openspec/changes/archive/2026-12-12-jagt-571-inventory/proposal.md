## Why

PMD and Checkstyle ship more rules than jagt runs; a rule without a verdict is an aspect nobody owns.

## What Changes

- `docs/rules/style/linters.md` states the chain and the verdict kinds; `gradle/linters.tsv` holds each off rule's verdict.
- `linter-inventory` fails a row its config contradicts, and a PMD exclusion without a row.

## Capabilities

### New Capabilities

### Modified Capabilities

- `engineering`: every linter rule has one verdict.
