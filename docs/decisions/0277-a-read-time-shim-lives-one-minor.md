# 0277 — A read-time shim lives one minor

[← decisions](README.md) · on: [0113](0113-the-deployment-record-is-the-only-deploy-store.md),
[0144](0144-what-was-told-once-is-one-ledger-written-by-the-reducer.md), [0155](0155-the-qa-role-is-called-acceptance.md)

## Status

Accepted 2026-12-04; the first state of the audit that found six readers with no end.

## Context

- Six readers in `core/task` loaded a state file written in an old shape: deployment, Master, qa, roles, told, report marker.
- None named when it goes, so each stayed past the release that stopped writing its shape.
- Every one stopped being written in 0.22.0 or earlier.

## Decision

- A reader of an old state shape is deleted at the first minor release after the release that stopped writing that shape.
- A reader already past that point is deleted at once; a current-shape file loads unchanged.
- A file older than the window loads as far as unknown keys are ignored; its old facts are not recovered.
- All six readers were past it: `LegacyDeployment`, `LegacyMaster`, `LegacyQa`, `LegacyRoles`, `LegacyTold`, `ReportMarkerMigration` are gone.
- The `legacy-readers` row of `fitness.yml` counts reader classes in `core/task` at zero.
- A new reader raises that row, and its decision names the release it ends at.

## Rejected

- A record class listing each reader with its drop release: with no reader left it would list nothing, and the row gates a new one.
- Keeping readers until a schema version field exists: the file has none, and a reader without an end is the defect.

## Reopen when

- A state file older than the window is met in use and its loss costs a task.
