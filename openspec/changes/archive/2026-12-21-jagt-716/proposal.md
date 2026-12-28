## Why

A task with a ticket and a `task_request.md` was reviewed against the ticket only, and the plan copied criteria from a document the request names, so each new answer rewrote the plan and reopened review.

## What Changes

- The plan and diff reviews quote the request and the ticket, the request first.
- A document the request names as source of truth is the review's yardstick.
- `plan.md` links each criterion to that document's sections.
- A review reads the document's entry file and only the linked sections.

## Capabilities

### Modified Capabilities

- `master`: a verdict rests on the request, the ticket and the document the request names.
