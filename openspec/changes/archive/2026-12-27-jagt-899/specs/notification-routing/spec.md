## MODIFIED Requirements

### Requirement: A point is routed to the channels jagt.yml lists, told once per key
A point is a fact that stands (`flow/role/Point`): an id and what makes it stand. `notifications.channels` SHALL name each channel
(kinds `desktop`, `teams`, `command`, `model`); `notifications.points` route a point to channels, each route with its own title and text.
A point nobody routes is told to nobody. `PointWatch` SHALL observe each persisted write and tell a standing point
once per (task, point, key, channel), in `ToldOnce.points`; one standing at start is told silently.
#### Scenario: One point, two channels
- **WHEN** `deployed` is routed to `desktop` and `team` and ABC-42 deploys
- **THEN** each channel gets its own text once; a restart tells nothing again
- **WHEN** `jagt.yml` holds no `notifications.points` route
- **THEN** jagt starts with one note that nothing will be told
- **WHEN** a route names an unknown point, channel, kind or placeholder
- **THEN** startup refuses with every problem in one report
- **WHEN** a `desktop`, `teams` or `command` channel cannot be reached
- **THEN** one WARN `notification not delivered` and one board-head mark name channel, point and cause; the delivery stays due
- **AND** it is retried after 10 s, 20 s, then every 30 s; the first success ends both

#### Scenario: A channel's webhook variable is unset
- **WHEN** a channel's `webhookEnv` names a variable that is unset at start
- **THEN** jagt starts without that channel: one WARN `start goes on without` names the channel, its variable and each point no other channel tells
- **AND** one board-head mark names the channel until a read finds the variable set; nothing is posted to it

## ADDED Requirements

### Requirement: A model channel runs its prompt on the headless model run
A `model` channel SHALL run its `prompt` file on the headless model run with its `tools` (MCP server names) within its `timeout`;
`model` and `effort` are optional; `timeout` is a duration such as `10m` and defaults to 5 minutes. The prompt file is read where a custom job's is.
The servers in `tools` are allowed in full, every tool of them. Its route needs no title or text.
#### Scenario: A listed server acts
- **WHEN** a `model` channel lists the server `browser` and its run is made
- **THEN** every tool of `browser` is allowed to that run, and no write verb is refused by name

### Requirement: A model channel's input is one JSON object
The input SHALL hold `point`, `deliveryKey`, `attempt`, `test`, `placeholders` (every placeholder's value),
and `title` and `text` when the route sets them.
#### Scenario: A point is sent
- **WHEN** `acceptance-passed` is routed to the `model` channel `chat` and ABC-42's acceptance passes
- **THEN** the prompt gets one JSON object with the point, the key, `attempt` 1, `test` false and every placeholder

### Requirement: A model channel that cannot run refuses startup
A channel with no readable `prompt`, a `timeout` that is no duration above zero, or a `tools` entry the agent CLI does not list
SHALL refuse startup, every problem in one report.
#### Scenario: A channel cannot run
- **WHEN** a `model` channel's prompt is no file beside `jagt.yml`, its `timeout` is `soon`, and `tools` names a server the agent CLI does not list
- **THEN** startup refuses with one report naming `prompt`, `timeout` and `tools`

### Requirement: A model channel answers one JSON object of a schema jagt owns
The answer SHALL hold `outcome` (`delivered`, `skipped` or `failed`), `reason`, `evidence`, and `retry` on `failed`.
A `delivered` answer SHALL carry non-empty `evidence`. A missing, invalid or late answer is `failed` with `retry` false: delivery is unknown.
#### Scenario: A point is delivered
- **WHEN** the answer is `delivered` with evidence
- **THEN** the delivery settles; one INFO `notification delivered` names channel and point
#### Scenario: A point is skipped
- **WHEN** the answer is `skipped` with a reason
- **THEN** the delivery settles and is never retried; one INFO `notification skipped` names channel, point and reason; no mark stands
#### Scenario: The answer cannot be trusted
- **WHEN** the run times out, answers no JSON, breaks the schema or answers `delivered` with no evidence
- **THEN** it counts as `failed`, never retried
- **AND** one WARN `notification not delivered` with cause `answer invalid` and one board-head mark say a post may have landed

### Requirement: A route's `when:` and the standing are read again at send
A route MAY carry `when:`, a map from a placeholder to `present`, `absent` or a value. Each entry SHALL hold for the delivery to become due.
A placeholder jagt cannot read is false. `when:` naming an unknown placeholder SHALL refuse startup.
At send, the point's standing and every `when:` entry SHALL be read again; a false one drops the delivery with one INFO `notification dropped`.
That read is the one gate: the first read only decides when a delivery is due.
#### Scenario: The condition holds later
- **WHEN** `acceptance-passed` is routed with `when: {request: present}` and ABC-42 stands with no request
- **THEN** no delivery is due; a later write that finds a request makes it due once
#### Scenario: The point no longer stands at send
- **WHEN** a delivery is due and its deploy is superseded before the send
- **THEN** the channel is not called; one INFO `notification dropped` names channel and point; the delivery settles
#### Scenario: A value cannot be read
- **WHEN** `when: {requestTitle: present}` is routed and the title cannot be read
- **THEN** the entry is false and no delivery is due

### Requirement: A delivery is recorded due and settled by its answer
For each (task, point, key, channel) `PointWatch` SHALL record the delivery as due in `ToldOnce.points` before its first send.
A `delivered` or `skipped` answer, a drop and a not-delivered end SHALL settle it. A due delivery SHALL be sent after a restart.
Its `deliveryKey` is one string made of the four, the same on every attempt and restart. A task-less point keeps today's in-memory retry.
#### Scenario: A restart with a delivery due
- **WHEN** jagt restarts while a delivery to `chat` is due
- **THEN** it is sent once after the start with the same key; a settled delivery is not sent
#### Scenario: A restart between a post and its answer
- **WHEN** jagt stops after a model posted and before the answer settled the delivery
- **THEN** the delivery is sent again with the same key, so the prompt can find its own post and answer `skipped`
#### Scenario: Two channels, one settled
- **WHEN** `deployed` is routed to `desktop` and `chat` and only `desktop` settles
- **THEN** only `chat` stays due

### Requirement: A failed delivery retries only when its answer says so
A `failed` answer with `retry` true SHALL be retried on the post backoff, 10 s, 20 s, then every 30 s,
until the route's `expires` since it became due.
`expires` defaults to 30 minutes on a `model` channel and to none on another kind.
Any other `failed` answer and the expiry SHALL settle the delivery as not delivered.
#### Scenario: A retry is asked for
- **WHEN** the answer is `failed` with `retry` true and a reason
- **THEN** it is retried after 10 s with the same key and `attempt` 2
#### Scenario: The window ends
- **WHEN** a delivery is retried past its `expires`
- **THEN** it settles as not delivered with cause `expired`

### Requirement: A delivery not delivered marks the board head, never a card
A delivery settled as not delivered SHALL give one WARN `notification not delivered` naming channel, point and cause,
and one board-head mark naming the channel. The mark SHALL stand until that channel's next `delivered` answer; a `skipped` answer does not end it.
#### Scenario: A retry is not asked for
- **WHEN** the answer is `failed` with `retry` false
- **THEN** no retry runs; one WARN and one board-head mark name channel, point and cause; the card stays as it was
#### Scenario: The channel works again
- **WHEN** a later delivery to the marked channel answers `delivered`, or a test send does
- **THEN** the mark ends

### Requirement: One delivery runs at a time per channel
A channel SHALL run one delivery at a time; the next waits in due order and holds no thread.
A `model` channel SHALL run on a lane of its own, never the pool `desktop`, `teams` and `command` share.
#### Scenario: Two points reach one channel
- **WHEN** `deployed` and `checks-green` for ABC-42 reach `chat` together
- **THEN** the second starts after the first answered
#### Scenario: A slow model channel
- **WHEN** `chat` runs a model for minutes and `deployed` is routed to `desktop`
- **THEN** the banner shows at once

### Requirement: A board verb sends a test point to one channel
The global verb `notify <channel>` SHALL send one test point to the channel the human names: `test` true, empty placeholders, one attempt,
never recorded in `ToldOnce.points`.
Its answer, or its failure's cause, shows as the verb's result; only a `delivered` answer ends the channel's mark.
It replaces nothing on a card: no task owns it. It is listed only while a channel is configured. The Master never presses it.
#### Scenario: A test to a marked channel
- **WHEN** `chat` is marked and the human sends it a test that answers `delivered`
- **THEN** the mark ends and no point is recorded as told
#### Scenario: A test fails
- **WHEN** the test answers `failed`
- **THEN** the verb shows its reason; marks and ledger stay as they were

### Requirement: A placeholder is declared once, in its sphere
A placeholder SHALL be declared once with its name, sphere and read. A route's text, a route's `when:` and the model input
SHALL read that one catalogue.
Names are letters in camel case. The spheres are request, task, deploy and board.
`{request}` is the first request's link and `{requestTitle}` its title. A placeholder jagt cannot read is empty.
#### Scenario: A placeholder is added
- **WHEN** a placeholder is declared with its sphere and read
- **THEN** a route's text, a `when:` entry and the model input accept it with no other edit
#### Scenario: The request's title
- **WHEN** `acceptance-passed` is routed to a `model` channel and ABC-42's request is titled `ABC-42 Fix login`
- **THEN** `placeholders.requestTitle` of the input holds that title and `placeholders.request` the link
