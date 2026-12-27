# 0376 — A code host read answers `Billed` through one mapping

[← decisions](README.md) · spec: [`principles`](../../openspec/specs/principles/spec.md) · on
[0371](0371-a-paid-read-answers-a-reading-and-its-cost.md), [0368](0368-port-reads-typed-counts-an-answer-read.md)

## Status

Accepted 2026-12-26 for register row P15.

## Context

- `CodeHostAssistant.readMergeRequest` and `readReview` are a model's calls: they cost tokens like the tracker reads (0371).
- `RequestNotes` reads (`awaitingReview`, `change`, `notes`, `reactions`) are free CLI calls, yet their callers read the host's failure sentence.
- `TrackerReads.billed` held the one mapping from an `Answer` to a `Billed`; the code host needed the same.

## Decision

- **`HostAnswers.billed(seam, answer)`** (`adapter/codehost/cli`) is the one mapping: facts `Read`, a credential rejection `Refused` naming the seam,
  any other failure or no answer `Unreadable(FAILED)`. `TrackerReads.billed` delegates to it.
- `readMergeRequest` and `readReview` answer `Billed`; `ReviewReader` keeps answering `Answer` to its callers.
- **`HostAnswers.noted(answer)`**: the four `RequestNotes` reads answer `Billed` costing `TokenUsage.NONE`, so the host's failure sentence travels
  with the reading. `post` stays an `Answer`: it is a write.
- `port-reads-typed` falls 15 to 9.

## Rejected

- A `Reading` for the notes reads, as 0371 rejected a `Reading` carrying usage: the failure sentence would be lost, and callers log and fault on it.
- A second mapping beside the tracker's: two places deciding what a rejected credential is.

## Reopen when

- `ReviewReader` hands a `Billed` to its callers, so the typed cause is read past it.
- A caller of a notes read needs the cause and not the sentence.
- `Reading.Unreadable` carries the failure sentence: the four notes reads then answer a `Reading`.
  It does since the window reads (`detail`).
