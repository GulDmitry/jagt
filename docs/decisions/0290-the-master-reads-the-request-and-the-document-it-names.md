# 0290 — The Master reads the request and the document it names

[← decisions](README.md) · spec: [`master`](../../openspec/specs/master/spec.md) · on [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-20.

## Context

- The Master read the ticket and hid `task_request.md` whenever a ticket existed.
- A request can name an outside document as the source of truth; the plan then copied its criteria.
- Each new answer changed the document, so the copy was rewritten and a review that had passed reopened.

## Decision

- **The Master reads `task_request.md` first, the ticket beside it**: the human's words rank first.
- **A document the request names as source of truth is the review's yardstick**: a dropped criterion is one it holds.
- **A plan's criteria for such a document are links to its sections**, never copies: a changed answer lands in the document.
- **A review reads that document's entry file and only the linked sections**, never the whole document.
- **A request and a ticket that conflict are a question for the human**: the code picks no side.

## Rejected

- A parser that fingerprints the copied criteria: links make the copy unneeded.
- The ticket alone as scope: it hides what the human named.

## Reopen when

- A plan of links is replanned as often as a plan of copies, measured on a task with a named document.
