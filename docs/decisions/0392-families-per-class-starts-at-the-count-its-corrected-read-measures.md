# 0392 — `families-per-class` starts at the count its corrected read measures

[← decisions](README.md) · rule: [`testing-suites`](../rules/testing-suites.md#hot-spots) · amends
[0302](0302-a-class-fixed-in-many-families-is-a-wide-state-holder-and-splits.md) · on [0176](0176-every-kind-has-a-ceiling.md),
[0251](0251-the-classes-the-fixes-return-to-are-named-at-every-release.md)

## Status

Accepted 2026-12-31.

## Context

- 0302 starts the row at today's worst value. Its read asked git for the `Defect-family` trailer, which git finds only in a
  commit's last paragraph.
- In the commit that added the row it saw 50 of 267 fixes and wrote 2; the whole commit body gives 5.
- Measured 2026-12-31 on `release` at a95347b71 and again at c96ea0c89, the whole body gives 5: `ConfigFile`, families E, F, G, H
  and M.

## Decision

- **The row starts at 5**, today's worst value by the corrected read. Nothing else of 0302 changes: the number only falls.
- The read and the number land in one commit: the row fails above its number and below it.

## Rejected

- Keeping 2: at a95347b71 25 classes hold more than two families, so the row stays red until their fixes leave the window.
- `ratchet: false`: a wide class could fill the headroom unseen (0176).

## Reopen when

- The read changes again and the count rises with no new fix.
