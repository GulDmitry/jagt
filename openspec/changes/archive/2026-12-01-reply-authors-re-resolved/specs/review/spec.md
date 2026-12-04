## ADDED Requirements

### Requirement: An unknown reply author is re-resolved before a ship
A ship, and the Master's check whether one is due, SHALL re-read the host's notes for each `Author: unknown <name>` block of `review_replies.md`
and rewrite its line to the kind the host names. A line the host still cannot name SHALL stay `unknown`; a file with no such line SHALL stay untouched.
#### Scenario: A draft written before its author was known posts as its kind
- **WHEN** `review_replies.md` holds `Author: unknown coderabbitai` for a thread whose note the host names as a bot and the ship runs
- **THEN** the line reads `Author: bot coderabbitai`
#### Scenario: A note the host cannot read leaves the line unknown
- **WHEN** the host cannot read the notes and the ship runs
- **THEN** the line stays `Author: unknown coderabbitai`
