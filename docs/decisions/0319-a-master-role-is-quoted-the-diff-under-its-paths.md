# 0319 — A Master role is quoted the diff under its own paths

[← decisions](README.md) · rule: [`master`](../../openspec/specs/master/spec.md) · on [0009](0009-what-jagt-can-read-it-reads-once-and-quotes.md),
[0038](0038-a-panels-first-role-writes-the-round.md)

## Status

Accepted 2026-12-23 with the commit landing it. Amends the diff bullet of 0009: the roles no longer share one diff.

## Context

- `MASTER_REVIEW` was the largest kind of jagt's own calls, 2026-12-14..20: 319 calls, 310M cached input.
  A review's median was 8 turns and 0.77M cached; the 25% of calls with 14+ turns held 49% of the cached input.
- Every role of a panel was quoted the whole diff, though a role's `applies` globs name the paths it judges.
  A role reading a diff it does not judge reads the rest with tools: more turns, each re-reading the cached prefix.
- The saving is not measured yet: the unknowns are per-file and per-result sizes. `assistant call tokens` now carries
  `prefixChars` and `resultChars` to judge it on the next 10 real rounds.

## Decision

- **A role with `applies` globs is quoted only the file diffs under them**; a role with none, the whole diff.
  A role with file diffs but none under its globs is quoted no diff and told so.
- **Lines that are no file diff** (repository headings, new files, totals, `omitted:`) stay for every role.
- **The diff is the last part of the quote**, after the ticket, notes, probes, settled decisions and human lines:
  roles keep the cached prefix those parts form (0038), a scoped diff cuts nothing before it.
- The round's fingerprint and the stored diff stay the whole diff: a scope changes what a role reads, never what a round is.

## Rejected

- A hard turn cap per review: a review ending with no verdict risks an unread round answered as clean.
- Every role reading the whole diff, as 0009 said: the saving it bought, one `git diff` per role, is kept by quoting.
- The diff in the cached system prompt: still overruled by 0038, and a scoped diff differs per role.

## Reopen when

- The next 10 `MASTER_REVIEW` lines show a median cached input not below 0.77M (the S1 median; 0.97M is the mean).
- A role misses a fact in a path outside its globs: its globs, not this rule, are then wrong.
