## MODIFIED Requirements

### Requirement: A start the server never finished is kept
A start SHALL be recorded, with its request, in `pending-starts.json` beside `state.json` before its first read or cut.
The record SHALL end once the task's state is written, and on every refusal. A held start's late run is the exception: where it is refused or fails, its record
SHALL stay as an interrupted start naming the cause, since no human is there to read the refusal.
A record that cannot be read SHALL never be written over: a start that needs the write is refused, and the file stays as it is.
A restart SHALL log `task start interrupted` with `key` and `cause` per leftover and keep it, once, on the first read of the record.
It ends on `resume <key>`, which runs the saved request again, on `resume <key> discard`, or once a task has that key. No task status exists for it.
#### Scenario: The server stops while the ticket is read
- **WHEN** jagt restarts after `do ABC-42 tighten the parser` was cut short at the ticket read
- **THEN** no task exists, the record holds `ABC-42` and the words, and the head shows one mark with them in its hover
- **WHEN** a start of your own words is cut short before its branch is named
- **THEN** its record holds the words under a generated key
#### Scenario: Resume or discard
- **WHEN** you run `resume ABC-42`, or `resume ABC-42 discard`
- **THEN** the start runs again from the saved words, or the record is deleted; either way the mark ends
#### Scenario: A held start comes to nothing
- **WHEN** a start held for memory is refused, or throws, at its late run
- **THEN** its record stays as an interrupted start, the head's mark naming the cause beside the words
#### Scenario: A record that cannot be read
- **WHEN** `pending-starts.json` holds text no reader accepts and a start begins
- **THEN** the start is refused, and the file is unchanged
