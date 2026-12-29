## Why

A live task relayed the same threads every auto-review round. The hand-back was refused for replies it had written,
the board's Post selected posted a block twice, a ship posted it a third time, and a repository cut from another base
refused every hand-back as uncountable.

## What Changes

- A relayed round is unanswered only while a relayed thread has no block in `review_replies.md`, never by the file's time.
- A post of a block already in `.jagt/posted_replies` is refused, and one post per task runs at a time; the board disables Post selected while a post is in flight.
- A ship's replies step names the notes the board posted, which the session must not post again.
- A repository the ticket's base branch does not exist in is counted against its own project's base.
