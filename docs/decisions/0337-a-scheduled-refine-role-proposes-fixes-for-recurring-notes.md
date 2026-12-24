# 0337 — A scheduled refine role proposes fixes for recurring notes, one request each, and merges none

[← decisions](README.md) · rule: [AGENTS.md "The human in the loop"](../../AGENTS.md#the-human-in-the-loop) · design:
[`roles/refine/design.md`](../../roles/refine/design.md) · on [0198](0198-the-acceptance-workspace-is-proposed-by-a-request.md),
[0231](0231-a-code-reviewer-role-posts-notes-on-requests.md), [0285](0285-a-guarantee-has-one-gate.md),
[0308](0308-a-repeat-fix-of-a-class-closes-it-by-structure.md), [0317](0317-a-fix-commit-carries-class-uncaught-and-prevents.md)

## Status

Accepted 2026-12-24 with the commit landing the role's first code: the design moves to `roles/refine/`, the `roles`
ceiling rises 5 to 6 by name (0176) and AGENTS.md names the tenth write.

## Context

- An agent's mistake is fixed in the system, never by hand. Three manual skills do it, each for one source:
  the Master's misses, the code reviewer's ratings, the stops. Each waits for a person to run it.
- A class seen in two sources is fixed twice, or in a home that cannot hold it (a brief line for a structural cause).
- 0308 and 0317 already key a fix by a class and name what prevents its repeat; no job reads those keys across sources.
- AGENTS.md lists seven writes to the code host unasked; a role proposing requests is a tenth.

## Decision

- **A `refine` role runs on a schedule and proposes**: a `BackgroundJob`, off by default, no region, no task, nothing on the board.
- **Its sources are jagt's own records**, each a typed observation with a typed failed read: review notes, findings with their
  resolution, red CI rounds, stops, acceptance failures, the Master's disagreements and, once archived, transcripts.
- **A class is two to four words**, the key of the `Class` trailer of 0317; a cluster is one class past a threshold,
  by default three requests in 30 days, at once for the kinds `security` and `data`.
- **The home is the first row of a configured mapping the class fits**: check, rule, skill, brief. A class that recurs after
  its home was accepted goes up to `architecture`, a decision record draft.
- **A proposal is proven by replaying one past task**: red on its diff, green on its fix. No proof, no request.
- **One request per proposal, on its own branch, never merged**: jagt's code commits, pushes that branch alone and opens
  the request, as 0198 does; a model writes only in a throwaway checkout, only under the paths its mapping row names.
- **The ledger is append-only with one writer**; `watching`, `proposed`, `accepted`, `rejected` and `recurred` are derived from
  entries and from what the host says of the request, never from a model's text.
- **A rule or check tied to a class and unmatched for 180 days gets a request proposing its removal.**
- The three lesson skills become the role's sources and its proof; none stays a parallel path.
- **Its first code raises three ceilings by this record** (0176): `roles` 5 to 6, `start-triggers` 64 to 65 and `spec-capabilities` 59 to 60.

## Rejected

- A role that edits the home itself: it holds no push credential, and a merge is the Master's move, not a proposal.
- One request per item: a single note proves no class; the threshold is the evidence.
- A model's judgement as the proof: it is the fact the replay exists to replace (0285, one gate where the harm crosses).
- Keeping the three skills beside the role: three paths to one fix, each with its own class vocabulary.
- A card per proposal: the board gains a row for what a request already shows.

## Reopen when

- Fewer than half of a quarter's proposals are merged: the threshold or the homes are wrong.
- A source's cursor loses an item twice: that source needs its own observation type.
