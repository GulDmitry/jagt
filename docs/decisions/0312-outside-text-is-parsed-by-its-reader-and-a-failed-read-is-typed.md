# 0312 — Outside text is parsed by its reader, and a failed read is typed

[← decisions](README.md) · rule: [`principles`](../../openspec/specs/principles/spec.md) ·
on [0250](0250-a-catch-names-its-failure-and-reports-it.md), [0285](0285-a-guarantee-has-one-gate.md),
[0291](0291-every-fact-the-chart-reads-is-a-typed-observation.md)

## Status

Accepted 2026-12-23. Proposal 5 of the whole-project review (JAGT-850). It applies 0291 to every read, not only to
the facts the chart reads.

## Context

- 136 of about 413 product fixes read a fact wrong from outside: the largest product layer, 23 of 52 since 2026-12-10.
- Read 2026-12-23, main sources: `Pattern.compile` 79 times in 43 `usecase` classes (core 18, adapter 17, surface 3);
  33 of the 79 sit in `service/gate`.
- A `catch` that returns `false`, `null` or an empty value: about 29 in `usecase`, 14 in `adapter`, 3 in `core`,
  4 in `surface` (a text match, an estimate).
- Such a `catch` turns "could not read" into "nothing there": the caller decides on a default nobody observed.

## Decision

- **Text from outside is parsed once, in the reader that owns its source**: a driver in `adapter/`, a message or a
  command line in `protocol/`, git's output in `service/git`, `jagt.yml` in `config/source`.
  - A use case past the reader takes a record, an enum or an id; it compiles no pattern.
  - `service/gate` reads `CommandLine` ([0310](0310-a-read-fence-is-an-allow-list-over-a-parsed-command.md)).
- **A read that can fail returns its failure as a value**: a sealed result with an unread variant and its cause.
  - No `catch` returns a default; a caller decides on the unread variant by name.
- **Hard check**, two rows, each a ratchet at today's count that only falls:
  - `patterns-outside-readers`: a scan of `Pattern.compile` in `usecase` main outside `service/git` and
    `config/source`; 79 less the readers' own, to 0.
  - `catch-defaults`: `SilentCatchFitness` counts, in main, a `catch` whose first statement returns a literal, `null`
    or an empty value; about 50, to 0.
- The task lands the rows and the first cut: `service/gate` on `CommandLine`, and the `catch` defaults on code-host
  and agent reads. Every later fix in a counted class lowers its row.
- Cost: two rows and one day for the first cut; the rest falls with the work that touches each class.

## Rejected

- No regular expression anywhere: a reader parses text; the rule is where, not whether.
- A generic `Try` or `Either` from a library: it types the container, never the cause a caller must name.
- A fix per site as it breaks: 136 fixes, and the layer is still the largest.

## Reopen when

- A row stays flat for a release while its classes keep taking fixes.
- A reader's package passes ten classes: it splits by source, never back into its callers.
