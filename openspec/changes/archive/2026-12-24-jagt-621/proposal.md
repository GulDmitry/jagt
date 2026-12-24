## Why

jagt routes a prompt typed after the cache lifetime to a fresh session, and the human cannot see when that happens.

## What Changes

- The hover of a card's badge, where the move is the human's, gets one line: how long the session stays warm, or that an
  answer starts a fresh session. With `cacheLifetime` 0, or no sign from the session yet, there is no line.
- `TaskView` carries `coldAt`, the epoch millis the cache goes cold; the board computes the line when it renders, no timer.

## Capabilities

### Modified Capabilities

- `cold-prompts`: the badge's hover says when the session's cache goes cold.
