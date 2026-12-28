# 0287 — A push to release waits on no local gate

[← decisions](README.md) · rule: [`ci`](../rules/ci.md) · replaces [0273](0273-a-push-to-release-runs-the-jobs-its-diff-reaches.md) ·
on [0233](0233-a-local-green-predicts-ci.md)

## Status

Accepted 2026-12-17; amended by [0289](0289-the-release-request-opens-behind-one-local-run.md).

## Context

- A push to `release` ran its jobs locally, then the release request ran the same jobs on the same tree in CI.
- On 2026-12-17 the push gate ran six minutes for a tree the request's CI was about to check.

## Decision

- **A push to `release` waits on no local run**: the request's CI checks each tree once.
- **`push-after-local-ci.sh` and its record go**; `ci-local.sh` stays to reproduce a CI job or a red on demand.

## Rejected

- Keeping the gate for pushes between releases: the request's CI is the one check, opened per push by the release rework.

## Reopen when

- A red on `release` blocks a contributor's branch for longer than one fix push.
