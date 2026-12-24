# 0332 — The architecture map holds 502 lines

[← decisions](README.md) · rule: [`AGENTS.md`](../../AGENTS.md) "Writing" · on [0331](0331-telemetry-is-an-allow-listed-seam.md)

## Status

Accepted 2026-12-24.

## Context

- The `map-lines` row held 500. Telemetry (0331) added a port and three package rows; merging four ports-table rows
  to stay inside it left 29 rows, and `PortsMapTest` reads at least 31 as proof that it parsed the whole table.
- A compression pass found no line to cut that keeps every fact.

## Decision

- `map-lines` rises from 500 to 502: the lines `ARCHITECTURE.md` holds once `Telemetry` and `DiagramCheck` each have their own ports-table row.
- The bound of `PortsMapTest` stays.

## Rejected

- Lowering the `PortsMapTest` bound: the test is the proof that every row was read.
- Merging unlike ports into one row to save a line: a row names the answer of its own ports.

## Reopen when

- `ARCHITECTURE.md` passes 502 lines.
