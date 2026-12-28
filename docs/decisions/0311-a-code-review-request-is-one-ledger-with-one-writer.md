# 0311 — A code-review request is one ledger with one writer

[← decisions](README.md) · rule: [`code-review`](../../openspec/specs/code-review/spec.md) ·
on [0144](0144-what-was-told-once-is-one-ledger-written-by-the-reducer.md),
[0231](0231-a-code-reviewer-role-posts-notes-on-requests.md), [0262](0262-the-model-check-finds-cycles-with-jgrapht.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-23. Proposal 4 of the whole-project review (JAGT-850), register P14.

## Context

- `job/codereview` took 16 fixes in 7 defect families in the 30 days to 2026-12-22: `PreShipReview` 8,
  `CodeReviewRound` 8, `CodeReviewPanel` 8, `BotAnswers` 6; `MasterPanel` 5 for the ship held while a read is pending.
- Each class decides "this diff was read", "this draft is owed" and "this note was posted" from its own copy.
- The class: one change read twice, a note posted twice, a draft pending after its thread resolved, a ship before
  the read, a failed read paid again on every poll.
- `ReviewLedger` keeps one mutable `LedgerRow` per request; six classes rewrite it through `update`, `add`, `keep`
  and `sign`.

## Decision

- **`ReviewLedger` is append-only**, one file per request under the code-review paths of the data layout; a request
  no task holds has one too.
  - Entries: `Read(diffKey, coverage)`, `Drafted(threadId, authorKind)`, `Posted(threadId, noteKey)`,
    `Failed(diffKey, cause)`, `Signalled(noteKey, counts)`, `Ended`.
- **One writer**: `CodeReviewPanel` appends. `PreShipReview`, `CodeReviewRound`, `BotAnswers` and the signal reader
  return entries.
- **Every answer is derived**: read (a `Read` of the current `diffKey`), owed (a `Drafted` with no `Posted`, its
  thread unresolved on the host), ship may go (read, none owed). The Master's ship hold reads the same value.
- **A post is keyed**: `noteKey` is the request, the thread and the text's digest; the writer refuses a held key.
  **A failed read is an entry**: a poll pays no second read for an unchanged `diffKey`.
- **The stored rows read as entries**: `LegacyLedger` turns a row's heads into `Read` and its keys into `Posted`.
- **Hard check**, two parts:
  - properties on the ledger under the model checker (0262): `at-most-one-post-per-note-key`,
    `ship-implies-read-of-current-diff-key`, `resolved-thread-owes-no-draft`, `failed-read-is-paid-once-per-diff-key`.
  - row `ledger-single-writer`: a scan for a ledger write call in main outside `CodeReviewPanel`, a ratchet at
    today's count falling to 0.
- Cost: one entry family, one writer, three derived views; one day in four steps.

## Rejected

- A fix per case: 16 fixes in 30 days. A set of posted keys in memory: a second home, lost on a restart (0285).
- The ledger inside `RoundKey` (0291): a key names a round. In `state.json`: a request no task holds has no task.

## Reopen when

- A fix lands for a double post, a ship before the read or a draft held after its thread resolved, or the ledger
  needs a second writer.
