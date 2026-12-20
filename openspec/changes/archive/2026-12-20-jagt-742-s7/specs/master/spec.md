## MODIFIED Requirements

### Requirement: A base-only move keeps the verdict
`MasterPanel.review` SHALL keep the last verdict, not ready too, while the hand-back keeps the inputs it read: own diff
identifier (`DiffReads.ownDiffId`), report kind, a digest of human lines, notes and probes, and the ticket's digest, no input while unread.
It answers the hand-back in front; a question, an unread round or an untracked file is never kept.
#### Scenario: An unchanged hand-back is not reviewed twice
- **WHEN** ABC-42 is rebased onto a moved base, hands back `no_changes` again, or follows a restart, over the same inputs
- **THEN** no role reads it; the last verdict stands, and none reads a hand-back whose pre-ship read is pending
#### Scenario: A reply or a change of its own
- **WHEN** ABC-42 is handed back with its own change, even inside a file the quote omits, a new report kind, human line, note or ticket text **THEN** each role reads again
