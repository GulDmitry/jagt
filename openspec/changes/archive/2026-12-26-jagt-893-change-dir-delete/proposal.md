## Why

`cd openspec/changes && find abc-42 -delete` passed `no-change-dir-delete`: `find` kept only operands spelling `openspec/changes`.

## What Changes

- The guards spec states that a deletion under `openspec/changes` is refused from any working directory.
- `find -delete` judges every operand, as `rm` does.
