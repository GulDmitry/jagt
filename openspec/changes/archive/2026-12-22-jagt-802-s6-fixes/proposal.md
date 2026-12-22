## Why

A green round naming only its head commit had an unknown key, so it relayed on every sweep.
A round unread for good (a red check naming no failing job, a command host with no `notesCommand`) was read again forever and told nobody.

## What Changes

- The head commit is part of every round's key, green or red.
- The third unread read of a task in a row puts one question to the human, naming the cause and its fix; a readable round ends the run.
- `RoundTrail.unread` logs the causes of the unread reads since the last readable round; `UnreadRounds` writes it and asks.

## Capabilities

### Modified Capabilities

- `review`: the head commit keys every round; an unread round asks the human on its third read.
