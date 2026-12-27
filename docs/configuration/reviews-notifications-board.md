# Keys: reviews, limits, notifications and the board's login

[← configuration](../configuration.md)

Every key below shows its shipped value and what it means. A commented key is off until you write it. `server:` is a second root, beside `orchestrator:`.

```yaml
orchestrator:
  # ── Review rounds ──────────────────────────────────────────────────────────────────────────────────────────
  codeReview:
    mrTitlePattern: "{ticket} {title}"
    postReviewReplies: true    # false leaves every reply a draft that you post yourself
    reviewReplyAuthors: []     # post a reply only where the note it answers is by these authors; empty = all; a bot it names also goes in reviewBots
    reviewBots: []             # accounts that are bots on every project, beside the host's own word; a project's own reviewBots adds to it
    repliesToPeopleUnasked: false # true lets the Master in act ship and post replies to people; each opens with the AI line asking for a rating

  # Unattended polling of open review requests: it only READS and DRAFTS, never ships, deploys or posts.
  # The one exception is `infraWait`: jagt re-runs a pipeline the host says died on infrastructure.
  # One model call per poll — 24h on one request is $3–$7.
  autoReview:
    enabled: false
    windowHours: 24         # stop polling a round this old
    minIntervalMinutes: 10
    maxIntervalMinutes: 60
    waitingMaxIntervalMinutes: 60    # a request only a reviewer can move on is read past the window too, lengthening to this

  # An approved request waits for your `deploy`. On, jagt presses it once when the code host approves,
  # after the same guards: checks green, no conflict, the base branch read-only. A conflict waits for you.
  # deploy:
  #   onApproval: false
  # `requireApproval: true` offers `deploy` only once the code host approves, to you and the Master alike; never on
  # a reviewed request. A press before then is refused naming this key.
  #   requireApproval: false

  # ── Infrastructure failures ────────────────────────────────────────────────────────────────────────────────
  # A pipeline the host says died on infrastructure, not on the code, is re-run by jagt after each wait here; one
  # still red after the last is handed to you, and the session never hears of it. The same waits space the probes of
  # a session whose dependency is down (`outcome=wait`). [] turns both off.
  infraWait:
    backoff: [5m, 15m, 45m]

  # ── Subscription limits ────────────────────────────────────────────────────────────────────────────────────
  # Read through the agent CLI's own stored login, never kept; shown in `stats` and told as a banner, never a gate.
  usageLimits:
    enabled: true             # false: nothing is read, told or shown
    every: 30m
    thresholds: [80, 95]      # % of a window, each told once per window period
    paidThresholds: [80, 95]  # % of paid usage's monthly limit; the first paid spend is always told
    wakeOnReset: false        # say one line to a session that stopped on a full window, when it resets
    # perTask:                # a task passing one limit stops as BUDGET, naming spent and limit; unset: no ceiling, whatever `enabled` says; a change needs a restart
    #   tokens: 5000000       # every token the task's sessions and jagt's reads handled
    #   costUsd: 25           # their cost at list price
    #   wallClock: 8h         # since the task's first recorded step

  # ── Safety ─────────────────────────────────────────────────────────────────────────────────────────────────
  startupChecks: true     # refuse to start when part of the installation is missing

  # ── Almost nobody sets these ───────────────────────────────────────────────────────────────────────────────
  # instance: live              # live | a name (a-z, 0-9, -): an isolated copy with its own folder under ~/.jagt/instances/<name>, tmux server and lock; read from `--orchestrator.instance` or ORCHESTRATOR_INSTANCE only, never from this file; `java -jar jagt-run.jar instance start <name>` sets it
  # livePort: 8290            # the live instance's board port: `server.port` follows it, and an isolated copy is refused on it
  # data: /data                  # everything jagt writes: state, tasks/<task>/worktrees/<project>, projects, logs; default ~/.jagt/data, outside the checkout; an existing <root>/data with a state stays
  # root: /path/to/jagt          # where jagt finds `jagt.desktop.yml.dist` and the roles; default the jagt checkout
  # previousData: ~/.jagt         # the older default data folder; what it holds is moved into the data folder once; default ~/.jagt
  # stateFile: /path/to/state.json   # where the tasks are kept; default `data`/jagt/state.json
  # board:
  #   dir: /path/to/board       # serve the board from this folder, relative: against `root`; an edit shows on reload; default the jar's copy
  # mcpUrl: http://127.0.0.1:8290/mcp                   # these three follow `server.port`
  # hookUrl: http://127.0.0.1:8290/api/agent/session
  # gateUrl: http://127.0.0.1:8290/api/agent
  # stub:
  #   script: …                # the e2e matrix's scripted agent
  # replay:
  #   file: …/recording.jsonl  # `agent.cli: replay` plays a stand run's sessions, reads and verdicts back, no model
  # configFile: cannot live here, it says where THIS file is:
  #   `--orchestrator.config-file=…` or `ORCHESTRATOR_CONFIG_FILE=…`

  # ── Notifications ──────────────────────────────────────────────────────────────────────────────────────────
  # A point is a fact that stands; a route tells it to a channel, once per fact. A point no route names is told to
  # nobody, and with no route at all the start says so. Shown: today's banners.
  # your-move: a task's move became yours, or an agent's own word to you   stopped: a stop, an ask or silence
  # auto-review: a review window elapsed, a poll gave up, a request is gone  conflict-stalled: a handed conflict stopped moving
  # request-opened: a task's request opened   housekeeping: orphaned worktrees, intake refused
  # install: restart needed   usage: a usage window filled   custom-job: a custom job answered notify
  # Also: checks-green, checks-failed, approved, deploy-pressed, deployed, deploy-conflict, reverted, merged, done,
  # master-sealed, master-asked-stop, master-left, master-unanswered, master-pressed-deploy, master-shipped-commented,
  # and <role>-passed, <role>-round-sent, <role>-declined of an enabled role.
  # stopped-<reason>: a stop of that reason, told in place of `stopped` once a route names it. Reasons:
  # not-reproducible, budget, protected-path, loop, infra. `stops.<reason>.role` names who can end it: {who}.
  # A title and a text are templates: {task} {alias} {ticket} {status} {said} {next} {project} {requests} {request}
  # {requestTitle} {pipeline} {sha} {board} {role} {stop} {who} {origin}; {title} {body} are the point's own words. A point raised with no
  # task (housekeeping, install, usage, custom-job) has no value for the task ones. A route with no text, an unknown placeholder,
  # a channel not under `channels` or an unknown point refuses the start, all problems at once.
  notifications:
    channels:
      desktop: { kind: desktop }                          # a banner; a click opens the task on the board
      # ops: { kind: command, command: ["sh", "-c", "curl -s -X POST -H 'Content-Type: application/json' -d @- \"$OPS_WEBHOOK\""] }
      #                                                   # stdin: one JSON object {"event","task","alias","title","body"}
      # chat: { kind: teams, webhookEnv: TEAMS_WEBHOOK_URL }   # a Workflows webhook URL in that env var; links in the text become buttons
      # poster: { kind: model, prompt: poster.md, tools: [browser], timeout: 10m }   # one model call; see "A model channel" below
    points:
      your-move:        [ { channel: desktop, title: "jagt · {alias} · {task} · {title}", text: "{body}" } ]
      stopped:          [ { channel: desktop, title: "jagt · {alias} · {task} · stopped", text: "{next}" } ]
      auto-review:      [ { channel: desktop, title: "jagt · {alias} · {task} · auto-review", text: "{next}" } ]
      conflict-stalled: [ { channel: desktop, title: "jagt · {alias} · {task} · conflict stalled", text: "{next}" } ]
      request-opened:   [ { channel: desktop, title: "jagt · {alias} · {task} · request opened", text: "{requests}" } ]
      housekeeping:     [ { channel: desktop, title: "jagt · {title}", text: "{body}" } ]
      install:          [ { channel: desktop, title: "jagt · {title}", text: "{body}" } ]
      usage:            [ { channel: desktop, title: "jagt · {title}", text: "{body}" } ]
      custom-job:       [ { channel: desktop, title: "jagt · {title}", text: "{body}" } ]
      # stopped-budget: [ { channel: desktop, title: "jagt · {alias} · budget stop", text: "{who}: {next}" } ]
      # acceptance-passed: [ { channel: poster, when: { request: present }, expires: 30m } ]   # a model route needs no title or text
    # stops:
    #   budget: { role: budget owner }
      # deployed: [ { channel: desktop, title: "jagt · {alias} · deployed", text: "{sha}" }, { channel: ops, title: "deployed", text: "{alias} is live: {sha}" } ]

  # ── Who may open the board ─────────────────────────────────────────────────────────────────────────────────
  # The board can deploy, close a task and start an agent, so beyond loopback it needs a login.
  auth:
    mode: none             # none | password | oidc. `none` is loopback only: a `server.address` beyond it, `allowedHosts`, or a non-loopback `server.publicUrl` refuses the start.
                           # `password` and `oidc` guard the board, /api and its streams; sessions and the Master reach /mcp and /api/agent/
                           # by their own token and worktree header, never a login.
    # oidc:                          # for `mode: oidc`; a missing key refuses the start
    #   issuerUri: https://sso.example.com/realms/main   # the provider's issuer; its discovery document is read on the first login
    #   clientId: jagt
    #   clientSecretEnv: JAGT_OIDC_SECRET   # the NAME of the environment variable holding the client secret, never the secret
    #   allowed: owner@example.com          # the one subject or email let in; any other login is refused
    # passwordHash: "$2y$10$…"   # a bcrypt hash, never the password: `htpasswd -nBC 10 "" | cut -d: -f2`
    # backoff:                           # `password`: a peer address failing the password `failures` times is refused 429 for `duration`
    #   failures: 5
    #   duration: 5m
    #   peers: 10000                     # addresses remembered; the least recently seen is dropped
    # allowedHosts: [jagt.example.com]   # further host names an ingress forwards the board under; `server.publicUrl`'s host needs no entry

# The board listens on loopback: with `auth.mode: none` it asks for no password and can deploy, close a task and start an agent.
server:
  address: 127.0.0.1
  port: 8290
  # forward-headers-strategy: native         # behind a TLS ingress: read X-Forwarded-*, so redirects and the peer address are the client's
  # servlet.session.cookie.secure: true       # behind TLS: the login cookie travels over HTTPS only
  # servlet.session.timeout: 30m              # idle time before a login ends
  # publicUrl: https://jagt.example.org   # the board's address as a human reaches it; every link jagt sends (banner, channels) starts with it;
  #                                        # blank = http://localhost:<port>. The mcp, hook and gate URLs stay loopback.
```

## A model channel

A `model` channel runs one prompt on the headless model run. jagt ships no chat driver.
The chat, the text of the post and the login are the work of your prompt and your MCP servers.

| key | meaning |
|-----|---------|
| `prompt` | a file beside `jagt.yml`; startup refuses a channel whose file cannot be read |
| `tools` | MCP server names; the run may use every tool of each; startup refuses a name the agent CLI does not list |
| `timeout` | the longest run, such as `10m`; default `5m`; a run still going then counts as failed |
| `model`, `effort` | optional; blank takes the headless run's own |

A route to a model channel may carry two more keys:

| key | meaning |
|-----|---------|
| `when` | a map from a placeholder to `present`, `absent` or a value; every entry must hold for a delivery to become due |
| `expires` | how long a retry may go on, such as `30m`; default `30m` on a model channel, none on another kind |

jagt reads the point and every `when` entry again at the moment of sending.
A false or unreadable entry drops the delivery with one INFO, and the channel is not called.

**Input.** The prompt gets one JSON object: `point`, `deliveryKey`, `attempt`, `test` and `placeholders` (every placeholder's value).
It also gets `title` and `text` when the route sets them.

**Answer.** The prompt answers one JSON object. jagt checks it against its own schema:

| `outcome` | meaning | what jagt does |
|-----------|---------|----------------|
| `delivered` | the post landed; `evidence` must say how you know | settles the delivery, one INFO |
| `skipped` | there is nothing to post, or the post already stands; `reason` says why | settles the delivery, never retried |
| `failed` | the post did not land; `reason` says why; `retry` says whether a new try can help | `retry: true` retries after 10 s, 20 s, then every 30 s until `expires`; else it settles as not delivered |

A missing, invalid or late answer counts as `failed` with `retry: false`, because the post may have landed.
A delivery that settles as not delivered gives one WARN and one mark on the board's head, never on a card.
The mark stays until that channel answers `delivered`. A `skipped` answer does not end it.

**At least once.** jagt records a delivery as due before the first send and keeps it across a restart.
A restart between the post and the answer sends the delivery again with the same `deliveryKey`.
Your prompt must find its own earlier post by that key and answer `skipped`.

**One at a time.** A channel runs one delivery at a time, on a lane of its own.
A slow model channel never delays another channel.

**Test.** The board verb `notify <channel>` sends one test point with `test: true` and empty placeholders.
Its answer shows as the verb's result. Nothing is recorded as told, and only a `delivered` answer ends the channel's mark.

Example: one post when a task's acceptance passed and its request is open.

```yaml
orchestrator:
  notifications:
    channels:
      poster: { kind: model, prompt: poster.md, tools: [browser], timeout: 10m }
    points:
      acceptance-passed: [ { channel: poster, when: { request: present }, expires: 30m } ]
```

### Placeholders

A placeholder is declared once, with its name, its sphere and its read.
A route's title and text, a `when` entry and the model input read the same catalogue.
A value jagt cannot read is empty, and a `when` entry for it is false.

| sphere | placeholders |
|--------|--------------|
| request | `{request}` (the first request's link), `{requests}`, `{requestTitle}` |
| task | `{task}` `{alias}` `{ticket}` `{status}` `{said}` `{next}` `{project}` `{role}` `{stop}` `{who}` `{origin}` |
| deploy | `{pipeline}` `{sha}` |
| board | `{title}` `{body}` `{board}` |

To add a placeholder, declare it with `add` or `fact` on `Declarations`, in the class of its sphere under
`orchestrator-backend/usecase/src/main/java/dev/jagt/orchestrator/notify/template/sphere/`.
Nothing else changes: routes, `when` entries and the model input accept the name at once.
