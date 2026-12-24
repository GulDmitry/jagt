## ADDED Requirements
### Requirement: jagt labels the requests it holds, as the project names
`requestLabels` of a project SHALL name labels for `opened`, `merged` and `stopped.<trigger>`; none by default, an event naming none costs no call.
`github` and `gitlab` set them; a refusal is logged at WARN with its cause and stops nothing.
#### Scenario: The three events
- **WHEN** jagt creates a request, !571 merges unasked of change, or ABC-42 stops on SHIPS **THEN** each adds its event's labels
- **WHEN** a round asked a change before !571 merged, or ABC-42 is paused **THEN** no label is added
