## Why

An acceptance flows command such as `npx playwright test` fails on a fresh clone: its dependencies were never installed, so the first check is lost.

## What Changes

- `flows` in `roles/acceptance/role.yml` gains `setup`, an argv list, and `lock`, file names relative to `flows.path`.
- jagt runs `setup` in `flows.path`, under `flows.timeout`, before the flows command when the SHA-256 of the `lock` files differs from the mark `jagt/setup-<role>`, or none exists. With no `lock` it runs every time.
- The mark is written after a success only. A failed or timed-out setup, or an unreadable lock file, makes the flows unprovable and the flows command does not run.
