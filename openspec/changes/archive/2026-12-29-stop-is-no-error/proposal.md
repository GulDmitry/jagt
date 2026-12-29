## Why

A board request cut by jagt's own stop (Ctrl+C) logged ERROR with a full stack trace, though a stop the human ordered is no failure.

## What Changes

- A request whose command ended with `Processes.Stopped` answers 503 and logs one INFO line, no trace.
