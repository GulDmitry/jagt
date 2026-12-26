## MODIFIED Requirements

### Requirement: A base-only move keeps the verdict
`MasterPanel.review` SHALL keep the last verdict, not ready too, while the hand-back keeps the inputs it read: own diff identifier
(`DiffReads.ownDiffId`), report kind, a digest of human lines, notes and probes, and the ticket's digest, no input while unread. It answers the
hand-back in front; a question, an unread round or an untracked file is never kept. Any file's change moves the key.

#### Scenario: An unchanged hand-back is not reviewed twice, a changed one is
- **WHEN** ABC-42 is rebased onto a moved base, hands back `no_changes` again, or follows a restart, over the same inputs
- **THEN** no role reads it; the last verdict stands, and none reads a hand-back whose pre-ship read is pending
- **WHEN** ABC-42 is handed back with its own change, a new report kind, human line, note or ticket text **THEN** each role reads again

#### Scenario: A verdict that could not be stamped again
- **WHEN** the last verdict of ABC-42 stands but stamping it for the hand-back in front fails, or ABC-42's worktree was removed
- **THEN** no role reads the round again, and the Master job's outcome names the failure, or is `Gone`
