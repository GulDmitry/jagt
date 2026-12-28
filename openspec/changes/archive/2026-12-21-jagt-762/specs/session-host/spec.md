## MODIFIED Requirements

### Requirement: A herdr read decides only what it read
Liveness SHALL be a foreground process other than the pane's own. No herdr socket, or a refused connection, SHALL list no window; any other
failed read SHALL be unknown, deciding nothing as with tmux. A job run SHALL list the session once for all its tasks (`ReadScope`). A window's
last activity SHALL be the time jagt last saw its screen change, which herdr does not report.

#### Scenario: A herdr window cannot be listed or its screen is read again
- **WHEN** herdr cannot list the session's tabs for any cause but an absent server
- **THEN** jagt opens and closes no tab, and logs `herdr windows unreadable` with the cause
- **WHEN** a screen is first read, then read again unchanged, then changed
- **THEN** its activity is the first read's time, unchanged, then the changing read's time

#### Scenario: closing an absent tab is a quiet success
- **WHEN** herdr refuses `tab.close` because the tab is already gone (`tab_not_found`)
- **THEN** jagt counts the window closed and logs no warning
