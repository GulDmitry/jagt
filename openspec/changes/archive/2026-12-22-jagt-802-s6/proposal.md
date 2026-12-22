## Why

A round whose ids could not be read still got a key from the brief's digest. Decision 0291 reads such a round again.

## What Changes

- `review` states that an unread round id refuses the sweep as unreadable and the next sweep reads again.
- `ReviewRound.roundIds` reads `CodeHost.roundIds`; `RoundReading.Round` carries them; `RoundVerdicts` keys and tags by `RoundKey`.
- The failing-line key, the brief-digest fallback and `ReviewFacts.keyOf` are deleted; row `round-key-reader` holds that at 0.
- A command host with no `notesCommand` reads every round as unread.

## Capabilities

### Modified Capabilities

- `review`: an unread round id is read again.
