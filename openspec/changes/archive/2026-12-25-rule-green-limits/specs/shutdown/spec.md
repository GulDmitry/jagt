## MODIFIED Requirements

### Requirement: A start the server never finished is kept
A start SHALL be recorded, with its request, in `pending-starts.json` beside `state.json` before its first read or cut.
The record SHALL end once the task's state is written, and on every refusal but a held start's late run, whose record SHALL stay as an interrupted start naming the cause.
A record that cannot be read SHALL never be written over.
A restart SHALL keep each leftover and log it once, on the first read of the record.

#### Scenario: The server stops while the ticket is read
- **WHEN** jagt restarts after `do ABC-42 tighten the parser` was cut short at the ticket read
- **THEN** no task exists, the record holds `ABC-42` and the words, and the head shows one mark with them in its hover
- **WHEN** a start of your own words is cut short before its branch is named
- **THEN** its record holds the words under a generated key
#### Scenario: A restart logs each leftover
- **WHEN** jagt restarts with a leftover record **THEN** it logs `task start interrupted` with `key` and `cause` once, and keeps the record
#### Scenario: Resume or discard
- **WHEN** you run `resume ABC-42`, or `resume ABC-42 discard`
- **THEN** the start runs again from the saved words, or the record is deleted; either way the mark ends
- **WHEN** a task with the key of a leftover record exists **THEN** the record ends; no task status exists for it
#### Scenario: A held start comes to nothing
- **WHEN** a start held for memory is refused, or throws, at its late run
- **THEN** its record stays as an interrupted start, the head's mark naming the cause beside the words
- **AND** no human is there to read the refusal
#### Scenario: A record that cannot be read
- **WHEN** `pending-starts.json` holds text no reader accepts and a start begins
- **THEN** a start that needs the write is refused, and the file is unchanged
