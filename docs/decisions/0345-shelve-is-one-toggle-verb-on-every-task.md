# 0345 — Shelve is one toggle verb on every task

[← decisions](README.md) · rule: [`board-workspace`](../../openspec/specs/board-workspace/spec.md)
· on [0275](0275-a-running-task-refreshes-its-local-files-by-a-verb.md)

## Status

Accepted 2026-12-24.

## Context

- The shelf flag is the server's, so every browser and the Master see one shelf; only a verb sets it.
- A `TaskAction` needs a `TaskCapability`; a `GlobalCommand` or tool raises `public-surface`.
- Two verbs (shelve, unshelve) would raise `capabilities` by two.

## Decision

- **`shelve` is one tool-group `TaskAction`, offered on every task**: it flips the flag;
  its label reads `Unshelve` once shelved.
- **It lives behind the card's overflow** (`rare`): seldom needed, so no card grows.
- **`capabilities` rises 20 to 21** (`fitness.yml`, 0176); `public-surface` stays: the verb is a `Move.actions()` entry.
- **The capability is built in the simulated world** of `job/fault`; `jobs-outside-simulation` stays.
- **The Master presses it** like any verb: `MasterMove`, one case in `roles/master/cases.md.dist`.
- **What it replaces**: a deployed task waiting a week for QA sharing the working list.

## Rejected

- Two verbs: a second capability for the same flag.
- A browser-side shelf: the board keeps no state, and the Master would not see it.

## Reopen when

- A task must shelve itself on a condition: an automatic rule would replace the press.
