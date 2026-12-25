## Why

`testsFor --paths=fitness.yml` printed `:propertyTest`, a task the root project lacks.

## What Changes

- `test-selection` gains the requirement that a jqwik class runs under `propertyTest` only in a module that has the task.
