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
  # stopped-<reason>: a stop of that reason, told in place of `stopped` once a route names it. Reasons: design,
  # not-reproducible, budget, protected-path, missing-check, loop, infra. `stops.<reason>.role` names who can end it: {who}.
  # A title and a text are templates: {task} {alias} {ticket} {status} {said} {next} {project} {requests} {request}
  # {pipeline} {sha} {board} {role} {stop} {who} {origin}; {title} {body} are the point's own words. A point raised with no
  # task (housekeeping, install, usage, custom-job) has no value for the task ones. A route with no text, an unknown placeholder,
  # a channel not under `channels` or an unknown point refuses the start, all problems at once.
  notifications:
    channels:
      desktop: { kind: desktop }                          # a banner; a click opens the task on the board
      # ops: { kind: command, command: ["sh", "-c", "curl -s -X POST -H 'Content-Type: application/json' -d @- \"$OPS_WEBHOOK\""] }
      #                                                   # stdin: one JSON object {"event","task","alias","title","body"}
      # chat: { kind: teams, webhookEnv: TEAMS_WEBHOOK_URL }   # a Workflows webhook URL in that env var; links in the text become buttons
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
      # stopped-design: [ { channel: desktop, title: "jagt · {alias} · design stop", text: "{who}: {next}" } ]
    # stops:
    #   design: { role: design approver }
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
