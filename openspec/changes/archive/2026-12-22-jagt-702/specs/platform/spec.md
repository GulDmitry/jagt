## MODIFIED Requirements

### Requirement: jagt shows every time in UTC and every text in English
`main` SHALL set the default locale to English and the default zone to UTC before anything else. The board SHALL format
every time in UTC and English, and mark UTC where a time is shown in full. Nothing jagt shows or writes SHALL depend on
the machine's or the browser's locale or zone. A board source outside `board/vendor` SHALL read the browser's clock
through `core/clock.js` alone (fitness row `board-clock`).

#### Scenario: A board in Berlin
- **WHEN** a task changed at 14:05 UTC and the board is open in a browser set to Berlin
- **THEN** its history reads 14:05

#### Scenario: A machine in Turkish
- **WHEN** jagt starts on a machine whose language is Turkish
- **THEN** every case change and every date it renders is the English one

#### Scenario: A board source reads the clock itself
- **WHEN** a board source outside `board/vendor` calls `Date.now()` or `new Date()` with no argument, `core/clock.js` aside
- **THEN** the `board-clock` check fails naming the file

#### Scenario: A board test renders a relative time
- **WHEN** a board test renders a countdown
- **THEN** it fixes the clock, so the text is the same on every run
