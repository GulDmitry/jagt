# 0349 — The proof of a refine change is its own capability

[← decisions](README.md) · rule: [`refine-change`](../../openspec/specs/refine-change/spec.md)
· design: [`roles/refine/design.md`](../../roles/refine/design.md)
· on [0337](0337-a-scheduled-refine-role-proposes-fixes-for-recurring-notes.md),
[0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-24 with the commit landing the model step for the homes `check` and `rule`.

## Context

- The refine spec held 189 of its 200 lines; the model step and its replay need about 40.
- Compression kept the old requirements whole, so no line could go.
- AGENTS.md "Writing": past a limit, compress, then split one level deep; never raise a page budget.

## Decision

- **How a check or a rule is written and proven is the capability `refine-change`**, beside `refine`; `refine` keeps its sources, ledger and requests.
- **`spec-capabilities` rises 60 to 61** (`fitness.yml`, 0176); `page-lines` and `sentence-words` stay.
- **The requests are the capability `refine-requests`**, `refine` holding its 200 lines again:
  `spec-capabilities` rises 61 to 62.
- **The model holds no tool and no write**: its answer is text, jagt writes the files under the home's paths, and the replay is the guard.
- **What it replaces**: a class of a check or a rule that stayed `watching` for want of a drafter.

## Rejected

- Raising `page-lines` for every spec: one page's growth would loosen the budget of sixty.
- A model with write tools in a checkout: a sandbox of the model, where the path check and the replay already bound the result.

## Reopen when

- A requirement family joins `refine` at its limit: split again, never raise `page-lines`.
- A replay needs more than one command per home kind.
