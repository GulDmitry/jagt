## Why

A delivery pipeline needs the tracker ticket moved and commented as a task goes: taken, request open, deployed, stopped, done. Some organisations
require a person to read every tracker post, so the write waits for approval unless the install turns on posting.

## What Changes

- `tracker.events.<event>` holds a `transition`, a `comment` and a `mode` (`draft` default, `post`); no event is set by default.
- A watcher on the state write fires the events; the task keeps one post per event, and a job sends what is approved.
- `approve-post` is offered only while a draft waits.
- The write goes through the assistant that reads the tracker; jagt holds no tracker credential.
