## ADDED Requirements
### Requirement: A start the server never finished is kept
A start SHALL be recorded, with its request, in `pending-starts.json` beside `state.json` before its first read or cut.
The record SHALL end once the task's state is written, and on every refusal.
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
