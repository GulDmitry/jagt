# 0387 — Checkstyle FileLength gates every file at 800 lines

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md)
· supersedes [0228](0228-a-class-stays-under-a-thousand-lines.md)
· on [0162](0162-a-check-holds-for-all-code.md), [0180](0180-each-spheres-industry-standard-is-jagts-floor.md),
[0279](0279-design-shapes-the-code-checks-only-gate-it.md)

## Status

Accepted 2026-12-28 by the owner's order.

## Context

- 0228 gated file length with a scan row, an exception list and a stale-exception row; 0279 already named Checkstyle `FileLength` its owner.
- Checkstyle's `FileLength` is the industry-standard check; its default `max` is 2000 (`FileLengthCheck.xml`, Checkstyle 14.5.0, checked 2026-12-28).
- Checkstyle runs on every source set of every module and of `build-logic/`, so one check holds for all code.

## Decision

- **No `.java` file passes 800 lines**: `FileLength` in `gradle/checkstyle/checkstyle.xml`, `max` 800, below the default.
- **The rows `class-lines` and `class-lines-stale-exceptions` are deleted**, and with them the exception list; no file is exempt.
- **A file over the limit is cut by responsibility and business case**, never by line count.
- **The scan engine's `min` support is deleted**: its one user was the stale-exception row.

## Rejected

- Checkstyle's default 2000: it passes files that already hold several responsibilities.
- Keeping the scan row beside Checkstyle: two gates for one question (0285).
- An exception list: a cut file would keep its exemption.

## Reopen when

- A file under 800 lines holds several responsibilities: a measure of cohesion replaces the count.
