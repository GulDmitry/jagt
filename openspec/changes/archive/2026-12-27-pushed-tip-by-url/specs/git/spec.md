## ADDED Requirements

### Requirement: A pushed tip is read where the remote holds it
`BranchPosition.pushedTip` SHALL read the tracking ref, else `git ls-remote` of the remote: a push by URL leaves no tracking ref.
A tip neither names SHALL stay blank, logged at WARN `pushed tip unread` with its cause, and the sweep's sentence SHALL say so.
#### Scenario: A pushed tip by URL, or unread
- **WHEN** ABC-42's branch was pushed by URL, no tracking ref **THEN** its pushed tip is the commit the remote holds
- **WHEN** neither ref nor remote reads **THEN** one WARN `pushed tip unread` names the cause; the sweep says `nothing unresolved, pushed tip unread`
