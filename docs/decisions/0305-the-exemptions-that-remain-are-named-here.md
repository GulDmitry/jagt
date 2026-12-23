# 0305 — The exemptions that remain are named here

[← decisions](README.md) · rule: [`testing`](../rules/testing.md) · on [0162](0162-a-check-holds-for-all-code.md),
[0239](0239-bad-practice-ratchet.md), [0248](0248-a-host-property-is-read-by-the-host-alone.md)

## Status

Exception to `no-system-current-time-millis`, `no-clock-system-utc`, `no-clock-system`, `spawn-owner`,
`post-construct-hooks` and `host-properties-owner`.
Owner approved 2026-12-05
Reviewer agreed 2026-12-23, the implementing agent's own diff read (no fresh reviewer ran)

## Context

- A `max 0` row that exempts a class by name needs the decision granting it (0239); none of these rows named one.
- Cutting each list showed which classes still need it: the other names (`static-state`, `spawn-owner-exec`, the boardTest classes) held nothing.
- A `max 0` archunit row naming a class in `except` without `exception` now fails the load.
- A `scan` row's `except` holds path globs, not classes: it stays free; a scan row's grant is `decision:` (`scripts-are-java`: 0227).

## Decision

| row | class | why it stays |
|-----|-------|--------------|
| `no-clock-system-utc` | `RuntimeWiring` | builds the one clock bean everything else receives |
| `no-clock-system-utc` | `StandClock` | the stand's wall clock, outside the application's context |
| `no-clock-system-utc` | `StandClockTest` | asserts the real machine clock is read |
| `no-clock-system-utc` | `OidcProviderModel` | a fake provider issues tokens stamped by real time |
| `no-clock-system-utc` | `HotSpotsTask` | a Gradle task in `build-logic`, no application context |
| `no-clock-system-utc` | `HotSpotFamiliesTask` | a Gradle task in `build-logic`, no application context |
| `no-clock-system-utc` | `WaitReportTask` | a Gradle task in `build-logic`, no application context |
| `no-clock-system` | `EvalStats` | an eval writes a real timestamp, outside the application's context |
| `no-system-current-time-millis` | `JobsWorldModel` | a static wait helper that reads real time beside the scheduler |
| `spawn-owner` | `ChildProcesses` | the owner that spawns and reaps every child |
| `spawn-owner` | `Git` | `build-logic`'s own process call, outside the application |
| `host-properties-owner` | `SystemHost` | the host's own property reads |
| `host-properties-owner` | `Executables` | resolves binaries from the home directory property |
| `host-properties-owner` | `StandInputs` | the stand reads its own `-D` inputs |
| `post-construct-hooks` | `AbortedConnectionFilter` | installs a log filter before the web server starts |

- Each row names this decision in `exception:`; a class not in the table fails its row.
- A boardTest class reads the clock its page context gives it, never the system's.

## Rejected

- One shared list for the three clock rows: a class listed on a row it never trips holds an exemption for nothing.

## Reopen when

- A class's need ends: its name leaves the row and the table.
