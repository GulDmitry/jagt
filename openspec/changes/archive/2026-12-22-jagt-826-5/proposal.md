## Why

Spec consistency is checked on every piece of work, not at a periodic review. A spec the CLI refuses must fail a root test.

## What Changes

- `SpecsValidTest` runs `openspec validate --strict` over every spec and open change; `testsFor` names it for any file under `openspec/`.
- A missing or older CLI fails it with the install command; it never skips.
- The `attention` page passes its line limit again.

## Capabilities

### Modified Capabilities

- `spec-changes`: the spec validity check; blank lines go from one requirement.
- `attention`: one WHEN/THEN pair on one line.

## Impact

`SpecsValid`, `SpecsValidTest`, `Classifier` of `testsFor`, `base/Dockerfile.ci`.
