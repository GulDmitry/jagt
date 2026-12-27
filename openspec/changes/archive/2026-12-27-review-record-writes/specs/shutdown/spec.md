## ADDED Requirements

### Requirement: A discard answers whether its record changed
`resume <key> discard` SHALL answer `start <key> discarded` once the record is written without the start.
Where the record cannot be written it SHALL answer `start <key> not discarded: <cause>`, and the start stays.
#### Scenario: The record cannot be written
- **WHEN** you run `resume ABC-42 discard` and `pending-starts.json` cannot be written
- **THEN** the answer reads `start ABC-42 not discarded: <cause>` and the mark stays
#### Scenario: A held start cannot be kept
- **WHEN** a held start is refused at its late run and its interrupted record cannot be written
- **THEN** the job fails naming the cause of the write, and the start stays held
