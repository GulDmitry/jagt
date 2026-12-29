## ADDED Requirements

### Requirement: Every post jagt makes leaves an audit line
`ChosenRequestNotes.post` SHALL log each post once: INFO `request note posted`, or WARN `request note post failed` with `cause` and `effect`.
Each line SHALL carry `project`, `url`, `replyTo`, `chars` and a short `hash` of the body, never the body. Post selected and the
code reviewer SHALL log their own `path` (`board`, `reviewer`). A ship's posts are the session's, over its own MCP, and leave none.
#### Scenario: A1 Two posts of one text
- **WHEN** ABC-42's Post selected sends one reply into note 21 twice
- **THEN** two `request note posted` lines carry the same `hash` and `replyTo`, and no line holds the text
- **AND** `picked replies done` names `task`, `path` `board`, `posted` and `failed`
