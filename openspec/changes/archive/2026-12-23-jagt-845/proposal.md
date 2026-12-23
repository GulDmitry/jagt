## Why

The `asked-human` step tells a session to apply the human's answer. An answer picking none of the options the session gave
was applied as a guess, and no note named it.

## What Changes

- A session whose answer picks none of its options asks once more, naming them, and applies none.
- A second such answer is applied as the nearest option, named on `OPEN QUESTIONS:`.
- The `session-brief` page is compressed by one line to stay within 200.

## Capabilities

### Modified Capabilities

- `session-brief`: the asking requirement; the few-turns requirement folds into fewer lines.
