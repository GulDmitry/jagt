## ADDED Requirements

### Requirement: A board test opens its page through the fixture
A board test SHALL open pages and move clocks through the fixture alone, so each page is counted and runs on its clock;
`boardtest-opens-via-fixture` counts a line that opens a page or context, moves a clock or closes a page outside it.

#### Scenario: A fixture page runs on the fixture's clock
- **WHEN** a board test sets the fixture's clock time and reads the page time
- **THEN** the page shows that time, not the machine's
