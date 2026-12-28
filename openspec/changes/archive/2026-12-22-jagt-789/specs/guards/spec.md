## ADDED Requirements

### Requirement: A session never waits in a loop
`ToolGate` SHALL refuse a shell line holding an `until`, `while` or `for` loop whose body runs `sleep`, and `watch`,
whatever bounds the loop: a wait that polls can outlive its limit. The refusal names the bounded forms, a background run
whose exit wakes the session and a call timeout. A loop or `sleep` only in quoted text or a heredoc body is data.

#### Scenario: A wait that polls
- **WHEN** a session's line is `until gh pr view 7; do sleep 30; done` or `watch ls`
- **THEN** refused, naming the background run and the timeout

#### Scenario: A wait that does not poll
- **WHEN** the line holds one `sleep`, a loop without `sleep`, or the loop only inside quotes
- **THEN** it passes
