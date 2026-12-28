# 0289 — The release request opens behind one local run

[← decisions](README.md) · rule: [`ci`](../rules/ci.md) · amends [0287](0287-a-push-to-release-waits-on-no-local-gate.md) ·
on [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-17.

## Context

- A tree is checked once: a local run is cheaper only before the release request exists, its CI cycle after.
- Two reds on the first release request each cost a full CI cycle and a log dig a local run would have caught.

## Decision

- **`release.sh` opens no request** unless `ci-local.ok` in the git common dir holds origin/release's head tree: exit 3, naming the command.
- **The record is the argument-free `ci-local.sh`**, green, on a checkout of that head; every pull-request job ran.
- **An open request asks for no local record**: a fix is pushed and the request's CI checks it.
- **`ci-local.sh` has no `push` mode and no `ci-local.push.ok`**: 0287 removed their reader.

## Rejected

- A local run per push to `release`: it repeats what the request's CI checks, see 0287.
- A second record for the request: `ci-local.ok` already names a tree and `release.sh` is its one reader.

## Reopen when

- A request's CI goes red after a green `ci-local.ok` on its tree twice in a month: the local image diverges.
