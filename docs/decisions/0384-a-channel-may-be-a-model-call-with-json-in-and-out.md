# 0384 — A channel may be a model call with JSON in and JSON out

[← decisions](README.md) · rule: [`notification-routing`](../../openspec/specs/notification-routing/spec.md)
· supersedes [0159](0159-notifications-are-points-routed-by-jagt-yml.md) in its last rejection, for a prompt the user configures
· on [0130](0130-every-third-party-is-a-configured-seam.md), [0217](0217-the-post-retry-and-the-login-lockout-stay-jagts-own.md),
[0285](0285-a-guarantee-has-one-gate.md), [0318](0318-an-mcp-server-is-named-on-its-seam.md)

## Status

Accepted 2026-12-27, by the commit landing the channel kind and its outbox; proposed the same day by the owner's order.

## Context

- A team chat has no webhook the owner can use; a signed-in browser reaches it, and a model can drive that browser.
- 0159 rejected a model posting in a person's name; the owner now wants it, set up by configuration alone.
- The `command` channel has one stdin JSON, a fixed 10 s timeout and any non-zero exit a failure: too short for a model.
- `PointWatch` writes `ToldOnce` before the post and `ChannelPosts` keeps pending posts in memory: a restart loses a post.
- One pool of 4 threads serves every channel: a model call of minutes would starve the banners.

## Decision

- **Building blocks only**: points, placeholders, a model call. The chat, the text pattern and the login are the user's prompt and `jagt.yml`.
- **Kind `model`**: `prompt` (a file), `tools` (MCP server names, 0318), `timeout`, optional `model` and `effort`.
  It runs on the headless assistant seam, where `--json-schema` constrains the answer; jagt names no vendor.
- **In**: one JSON object holding the point, the delivery key, the attempt, `test` and every placeholder's value.
  **Out**: a schema jagt owns: `outcome` (`delivered`, `skipped`, `failed`), `reason`, `evidence`, and `retry` on `failed`.
- **A missing, invalid or late answer is `failed`, never retried**: the post may have landed, so delivery is unknown.
- **A route may carry `when:`** over placeholder values; a value jagt cannot read is false (fail closed).
- **One gate** (0285): the point standing and `when:` hold on a fresh read at send, else the delivery is dropped with one INFO.
  The read at the observation only decides when a delivery is due.
- **At least once, by an outbox**: `ToldOnce` records a delivery as due, `delivered` or `skipped` settles it, a restart keeps it.
  The delivery key is the same on every retry; the prompt dedupes on it.
- **`failed` with `retry: true` retries** on the 0217 backoff within the route's `expires`. Else, and past it, the delivery settles
  as not delivered: one WARN and one board-head mark until that channel's next `delivered`, never a card mark.
  A test send is the read that runs while the mark stands.
- **One delivery at a time per channel**, on a lane of its own, never the shared pool.
- **A board verb `notify <channel>` sends a test point** to one channel: `public-surface` 88 to 89 (0176), replacing a real post.
- **Placeholders are grouped by sphere** (request, task, deploy, board), each declared once beside its read. A route and the model input
  read the one catalogue. The request sphere adds only its title; its link is `{request}`.

## Rejected

- A model deciding what to post: the point and `when:` decide, the model delivers.
- A new point or a vendor driver for the chat: a route on `acceptance-passed` and the user's prompt do it.
- Retrying an unreadable answer: a duplicate post is worse than a missed one.
- A gate in the prompt alone: a prompt duty is no gate.

## Reopen when

- A missed post costs a user more than a duplicate, or a model's `evidence` is wrong in a measured share of `delivered` answers.
