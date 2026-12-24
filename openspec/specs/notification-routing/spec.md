# notification-routing Specification

## Purpose
Holds which facts jagt tells, to which channel and once; read it before adding a notification point or a channel.

## Requirements

### Requirement: A point is routed to the channels jagt.yml lists, told once per key
A point is a fact that stands (`flow/role/Point`): an id and what makes it stand. `notifications.channels` SHALL name each channel (kinds `desktop`,
`teams`, `command`) and `notifications.points` route a point to channels, each route with its own title and text. A point nobody routes is told to
nobody. `PointWatch` SHALL observe each persisted write and tell a standing point once per (task, point, key), in `ToldOnce.points`; one standing at
start is told silently.
#### Scenario: One point, two channels
- **WHEN** `deployed` is routed to `desktop` and `team` and ABC-42 deploys
- **THEN** each channel gets its own text once; a restart tells nothing again
- **WHEN** `jagt.yml` holds no `notifications.points` route
- **THEN** jagt starts with one note that nothing will be told
- **WHEN** a route names an unknown point, channel, kind or placeholder
- **THEN** startup refuses with every problem in one report
- **WHEN** a channel cannot be reached
- **THEN** one WARN `notification not delivered` and one board-head mark name channel, point and cause; the point stays untold
- **AND** it is retried after 10 s, 20 s, then every 30 s; the first success ends both

#### Scenario: A channel's webhook variable is unset
- **WHEN** a channel's `webhookEnv` names a variable that is unset at start
- **THEN** jagt starts without that channel: one WARN `start goes on without` names the channel, its variable and each point no other channel tells
- **AND** one board-head mark names the channel until a read finds the variable set; nothing is posted to it

### Requirement: A role declares its points
`roles/<id>/role.yml` `points` SHALL list `passed`, `round-sent` or `declined`; each stands as `<id>-<kind>`. A disabled role contributes no points
and a route naming one is inert, with one startup WARN.
#### Scenario: A role is disabled
- **WHEN** acceptance is disabled and a route names `acceptance-passed`
- **THEN** it is never told, and startup warns once

### Requirement: A teams channel posts an Adaptive Card to a Workflows webhook
A channel of kind `teams` SHALL post the point's title and text as an Adaptive Card within 10 s. The URL is held in the environment variable
its `webhookEnv` names; each link in the text is an `Action.OpenUrl` action. An answer other than 2xx, an unreachable host or an unset
variable is a failure naming the host, never the URL, which is a secret; the channel's retry and report apply.
A `teams` channel with no `webhookEnv` SHALL refuse startup; one whose variable is unset at start is dropped.
#### Scenario: A point is told to Teams
- **WHEN** `deployed` is routed to a `teams` channel and its text holds `http://localhost:8290/?task=ABC-42`
- **THEN** one card with that title and text posts, with one `Action.OpenUrl` action for the link
- **WHEN** the webhook answers 400
- **THEN** the failure names the host and the status, and the point stays untold

### Requirement: A link names the board's public URL
A link jagt sends to a human (banner, channel message, startup banner) SHALL start with `server.publicUrl` when it is set,
else with `http://localhost:<port>`.
The URLs a session reaches jagt by (mcp, hook, gate) SHALL stay loopback.

#### Scenario: A public URL is set
- **WHEN** `server.publicUrl` is `https://jagt.example.org` and a notification names `ABC-42`
- **THEN** its link is `https://jagt.example.org/?task=ABC-42`

#### Scenario: No public URL
- **WHEN** `server.publicUrl` is blank
- **THEN** links name `http://localhost:<port>` as before

### Requirement: A post the delivery backlog rejects is retried
A post the full delivery backlog refuses SHALL count as a channel that cannot be reached. It stays pending.
One WARN and one board-head mark name channel, point and cause `channel backed up`. It is retried on the same backoff until it lands.
#### Scenario: The backlog is full
- **WHEN** a point is posted while the delivery backlog is full
- **THEN** it is not dropped; one board-head mark names the channel and the cause
- **AND** it is retried after 10 s and delivered once the backlog accepts it

### Requirement: A wait on you is told again
`YourMoveJob` SHALL tell a question or a plan again each hour it stays yours since its last tap, its title ending "(still waiting)".
#### Scenario: A question stays open
- **WHEN** a question has been yours for an hour since the tap **THEN** you are pinged again
- **AND** a round or an approval waiting on you is not

### Requirement: A stop's reason picks its point and names who ends it
A stop trigger SHALL carry a reason or none: `design`, `not-reproducible`, `budget`, `protected-path`, `missing-check`, `loop` or `infra`.
Each reason has the built-in point `stopped-<reason>`. A stop with a reason SHALL tell that point where `notifications.points` routes it,
else `stopped`; a stop with no reason tells `stopped`.
`notifications.stops.<reason>.role` names who can end that stop; `{who}` fills it, empty where unset.
A key naming no reason SHALL refuse startup.
#### Scenario: A design stop is routed to its role
- **WHEN** `stopped-design` is routed to `team`, `notifications.stops.design.role` is `design approver` and ABC-42 stops with reason `design`
- **THEN** `team` is told once with `{who}` as `design approver` and `stopped` is not told for that stop
#### Scenario: A reason nobody routes
- **WHEN** ABC-42 stops on `budget` and only `stopped` is routed **THEN** `stopped` is told as before
#### Scenario: An unknown reason
- **WHEN** `notifications.stops` holds the key `cost` **THEN** startup refuses naming it and the seven reasons
