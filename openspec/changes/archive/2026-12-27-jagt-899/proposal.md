## Why

The owner wants one post to a team chat when a request is ready for review, sent through a signed-in browser. A webhook cannot do it.
A model can, if jagt gives it a point, placeholders and a contract. jagt stays a set of building blocks; the chat and the text are the user's.
Today a restart loses a pending post, a failure has one class, and a channel has no test send.

## What Changes

- A channel kind `model`: a prompt file, MCP server names, a timeout; one JSON object in, a schema jagt owns out
  ([0384](../../../docs/decisions/0384-a-channel-may-be-a-model-call-with-json-in-and-out.md)).
- A route may carry `when:` over placeholder values and `expires`; the standing and `when:` are read again at send.
- A delivery is recorded as due and settled by its answer: it survives a restart, and its key is stable across retries.
- A failed delivery retries only when its answer says so; else it settles as not delivered with one WARN and one board-head mark.
- One delivery at a time per channel, off the shared pool; a board verb sends a test point to one channel.
- Placeholders are declared once per sphere; the request sphere gains `{requestTitle}`.
  Today a name sits in `MessageTemplate.PLACEHOLDERS` and its read in `TaskFields.of`: one holder takes both, and
  `reviews-notifications-board.md` says how a placeholder is added.

## Out of scope

- A chat vendor driver, a composite point, more request placeholders (state, open threads, head, environment).
- A task-less point's outbox: it keeps today's in-memory retry.
