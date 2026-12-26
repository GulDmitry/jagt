# 0374 — A board test owns its isolation

[← decisions](README.md) · spec: [`board-test`](../../openspec/specs/board-test/spec.md) · on
[0229](0229-board-test-floor.md),
[0187](0187-a-suite-creates-no-more-spring-contexts-than-its-ceiling.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-26 for register row P19, awaiting the owner's acceptance.

## Context

- 16 fixes of the register (14 of family L) met a board case sharing a live job, a page of its own or a running page clock.
- The checks landed with `ea3be0d4e`; this record states the rule they hold and what they leave open.

## Decision

- **The fixture is the only way to open a page**: `BoardBrowser` and `BoardPageContext` open pages and contexts, install the
  page clock and count each page; row `boardtest-opens-via-fixture` counts a line outside them, max 0.
- **The board context schedules only the job a test ticks**: `FakeBreakableJob.OnlyThisJob` is its whole job catalog; row
  `boardtest-no-live-job` counts a second context or catalog and a `runNow` of another job, max 0; `BoardNoLiveJobTest` pins the catalog.
- **A case seeds the state a job would write** through `StateService`, never by waiting for a job.
- `NoChildLeftBehind` stays.

## Not caught

- Five of the 16 fixes predate the catalog and no row names their cause; with one job in the catalog, the folder reset has no writer left to race.

## Rejected

- An inert twin per assistant and ticket reader: the catalog holds no job that calls them, so a twin would guard nothing.
- A paused page clock for every page: cases that read elapsed time would each re-enable it.

## Reopen when

- A board test flakes on a job, a page or a clock the rows count as owned by the fixture.
- A second job enters the board catalog.
