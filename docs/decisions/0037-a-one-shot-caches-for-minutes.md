# 0037 — A one-shot caches for minutes

[← decisions](README.md) · rule: [`seams`](../rules/seams.md#every-assistant-call-is-metered)

## Status

Accepted 2026-10-13.

## Context

Task transcripts 2026-10-02..13: cache writes cost more than reads, 37M written at 2× against 483M read at 0.1×.
Headless first calls wrote 26.3M of the 37M, all at the 1h TTL, a median 45k each. Of 739 headless runs, 21 read
more than the common prefix from an earlier run, one of them more than 5 minutes later. A run lasts 0.5 minutes,
1.6 at p90.
Measured 2026-11-08 (`finished.jsonl`, 49 tasks, 75 gaps): a round's end to the next round's start, median 22 minutes,
17 % under 5, 73 % under 60; a headless `-p` on a subscription writes at the 1h TTL unless forced (CLI 2.1.311).
At about 1.5 gaps per task the 1h write breaks even near 3 rounds (estimate): the 5m TTL stays.
Measured 2026-12-20 (live log): 70 intake polls, 10 minutes apart, each wrote its ~147K prefix again at 1.25×, the 5m
cache expiring between polls. Under the 1h TTL a poll writes once an hour at 2× and reads the other five at 0.1×: about
3× cheaper (estimate). This meets the first Reopen condition below.

## Decision

- Every `HeadlessClaude` run, the Master's included, runs with `FORCE_PROMPT_CACHING_5M=1`, bar the polled kind below:
  a 5m write costs 1.25×, a 1h write 2×.
- A polled kind whose configured cadence is over 5 and at most 60 minutes (today `INTAKE`, `tracker.everyMinutes`) runs with
  `ENABLE_PROMPT_CACHING_1H=1` instead; a cadence of 5 or less, or over 60, keeps the 5m TTL.
- Interactive sessions keep the 1h TTL: their next turn may come after five minutes.

## Rejected

- The 4-argument `ProcessRunner.run` with an environment map: 49 test stubs would change for one variable.

## Reopen when

- `stats` shows headless COLD starts rising: the shared prefix expiring between runs costs more than it saves.
- A panel's first role outruns the 5-minute window, so the later roles find the round expired ([0038](0038-a-panels-first-role-writes-the-round.md)).
