## ADDED Requirements

### Requirement: A file the plan does not list is advice, never a stop
The Master SHALL quote each file in `<plan_scope>` in a finding of severity `noise`, one per file, and `plan lists no files` as one such finding.
Such a finding SHALL be advice, a `#` line of `master-review.md`: it never stops a round and never refuses `ready` ([`Only blocking, wrong and unproven stop a round`](#requirement-only-blocking-wrong-and-unproven-stop-a-round)).
Whether the file is unasked scope stays the `unasked scope` pattern's, judged from the ticket and the diff.
#### Scenario: A diff touching an unlisted file
- **WHEN** a round's diff changes a file the plan's `## Files` section does not list and the change does what the ticket asks
- **THEN** the verdict is `ready` and `master-review.md` carries the file as advice
