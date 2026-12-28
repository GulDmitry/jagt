## MODIFIED Requirements

### Requirement: A request's threads are read through every page up to a ceiling
jagt SHALL read a request's review threads or discussions page by page, 100 at a time, up to 50 pages.
Where a host still holds more after 50 pages, jagt SHALL log a WARN.
The WARN SHALL name the request and the cause, and say that the thread count is a floor.
#### Scenario: A request holds more than 100 threads on GitHub
- **WHEN** the first page of review threads names a next cursor
- **THEN** jagt reads the next page with that cursor and counts the unresolved threads of both pages
#### Scenario: A request holds more threads than the pages read
- **WHEN** the 50th page of discussions is full
- **THEN** jagt logs a WARN that the thread count is a floor and answers with the 50 pages read
