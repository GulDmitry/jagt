## MODIFIED Requirements

### Requirement: A round brief quotes the newest lines of a failing check
A review round's brief SHALL quote at most the newest 100 lines of a failing check's text.
It SHALL name the count of earlier lines left out.
#### Scenario: A failing check's log is longer than its cap
- **WHEN** a check's failure text holds 101 lines
- **THEN** the brief's checks section starts with "… 1 earlier lines" and holds the newest 100
