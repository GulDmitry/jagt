## MODIFIED Requirements

### Requirement: A review read is bounded
The host's driver (`CodeHost.openThreads`) SHALL read a request's unresolved threads, never the model.
It SHALL list the 20 oldest with link and every note, and their total. It SHALL read every discussion page.
The round brief SHALL say how many threads were left out; a later round brings them once these are answered.

#### Scenario: More threads than the cap
- **WHEN** a request holds 173 unanswered threads **THEN** the round lists 20 with text, says 173, names 153 left out


## ADDED Requirements

### Requirement: A review sweep is one narrow model call
The review sweep SHALL ask the model for the request, its approval, its pipelines, merged and closed, and no thread.
A sweep read that came back with nothing SHALL NOT be asked again.

#### Scenario: A read that came back empty
- **WHEN** the model's sweep of a request ends with no answer **THEN** one model call was paid, and no second
