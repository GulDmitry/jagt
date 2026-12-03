## MODIFIED Requirements

### Requirement: A window jagt opens unasked never takes focus
Any session-host window and viewer tab jagt opens unasked SHALL open without taking focus: the window detached, the kitty tab with
`--keep-focus`, the Ghostty tab reselecting the previous one. Only `focusTaskWindow` and `reveal` SHALL select a window or raise the
viewer; the Login the human presses selects its own window, and a window replacing the one in front takes its place there.
#### Scenario: A session starts while the human works in another
- **WHEN** the human works in task `a1`'s session and jagt restarts task `a2`'s session or opens its own window
- **THEN** `a2`'s window or tab opens without taking focus and `a1` stays in front
- **WHEN** the human presses Focus on `a2`
- **THEN** `a2`'s window comes to the front
#### Scenario: A session restarts while the human looks at it
- **WHEN** the human looks at task `a2`'s window and jagt restarts `a2`'s session
- **THEN** `a2`'s new window is in front, never a neighbour of the closed one
