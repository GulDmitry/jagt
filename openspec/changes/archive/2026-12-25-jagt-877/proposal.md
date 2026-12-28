## Why

A replayed run reached no host, so its request's round read as unread: the sweep asked the Master a question the recording holds no decision for.

## What Changes

- The `replay` code host reads every request's round as read: no open thread, no failing job, a head that never moves.
