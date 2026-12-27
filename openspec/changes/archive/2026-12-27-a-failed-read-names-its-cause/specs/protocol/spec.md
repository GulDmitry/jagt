## MODIFIED Requirements

### Requirement: A paid read is judged and asked again
For a paid read jagt is the sender: `protocol/TicketRead`, `RoundRead` and `RowStatusRead` SHALL judge the answer, and its violations ride into
the next ask: the identical question returns the identical answer. A verdict, press and row status are types, never Strings.
#### Scenario: A false "does not exist"
- **WHEN** the read says a ticket that plainly exists does not
- **THEN** it is asked again, up to three times, each attempt told what the last got wrong
#### Scenario: The wrong ticket
- **WHEN** the read answers about a different key, or with no key or link **THEN** no task opens, and the message says why
#### Scenario: Prose instead of the object
- **WHEN** a paid call answers in prose, not the schema's object **THEN** it is asked once more at once, both calls billed; a failed call is not
#### Scenario: A word outside the vocabulary
- **WHEN** a review answers a verdict, or an acceptance row a status, that names none of the declared words
- **THEN** it is asked once more, told the field, then failed with its cause on the card; an undeclared field is ignored; a `failure` of `none` is no failure (`RoundRead.failureOf`)
