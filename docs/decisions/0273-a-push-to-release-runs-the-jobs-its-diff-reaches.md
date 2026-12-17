# 0273 — A push to release runs the local CI jobs its diff reaches

[← decisions](README.md) · amends: [0233](0233-a-local-green-predicts-ci.md) · rule: [`ci`](../rules/ci.md)

## Status

Accepted 2026-11-30; superseded by [0287](0287-a-push-to-release-waits-on-no-local-gate.md).

## Context

- Every push to `release` ran all eight pull-request jobs locally, about 16 minutes warm (2026-11-24: test 189 s, heavy 220,
  stand 136, stand-kind 280, install 14, audit ~82), though most diffs reach only `test`.
- `release` reaches users only through the standing request into `main`, whose CI runs every job.

## Decision

- **`ci-local.sh push` runs the jobs `ciJobsFor` names** for the diff since `origin/release`; green, it records the tree in
  `ci-local.push.ok`.
- **`stand` and `stand-kind` run only in the release gate**, never per push.
- **`push-after-local-ci.sh` accepts that record for a push landing on `release` alone**; a hotfix, whose request merges
  into `main` directly, needs the argument-free record.
- **The argument-free `ci-local.sh` stays the release gate**, green before the request merges into `main`.

## Reopen when

- A CI red on the standing request follows a scoped local green on a job `ciJobsFor` did not select.
