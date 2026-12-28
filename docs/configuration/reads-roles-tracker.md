# Keys: reads, roles and the tracker

[← configuration](../configuration.md)

Every key below shows its shipped value and what it means. A commented key is off until you write it.

```yaml
orchestrator:
  # ── Reading tickets, merge requests and review rounds ──────────────────────────────────────────────────────
  # The only place jagt spends model money. Each read is a HEADLESS one-shot of your agent CLI: no interactive
  # login, and a plugin's MCP server only with `user` in settingSources. Read docs/installation.md before trusting it.
  # `agent.cli: stub` (the e2e matrix's) replaces the task agent alone: `do` and the reads still run `claude.command`.
  assistant:
    model: haiku                        # blank inherits your own; the reads are mechanical
    settingSources: user,project,local  # NOT `project` alone: the call runs from a temp dir, which has none
    maxCostUsd: 2.55                    # a headless call stops at this spend and its read fails naming it
    # maxTurnsByKind:                       # a read of that kind fails past this many model turns; 0 lifts a cap
    #   REVIEW_SWEEP: 8                      # the default; every other kind has none
    breakerFailures: 3                  # consecutive model-provider failures (5xx, overloaded, network; never a usage limit) that stop every headless read
    breakerCooldown: 5m                 # how long reads stay stopped; then one probe read closes the breaker on success, re-opens it on failure
    # allowedTools: [mcp__your-jira-mcp, mcp__your-gitlab-mcp]   # a bare server gives a read its get*/list*/search*/
    #                     # read*/fetch*/find*/describe*/lookup*/*discussions*/*notes* tools, a full tool name
    #                     # that tool too; the Master's review calls these alone, and with none it loads no server
    # mcpConfig: /path/to/mcp-servers.json   # pin the servers instead of inheriting all of them; handed to `claude --mcp-config` as is
    # mcpConfigByKind:                       # one list per kind of read, so a cheap one loads only what it needs
    #   TICKET_READ: /path/to/tracker-only.json     # falls back to mcpConfig, then to your own configuration
    #   REVIEW_SWEEP: /path/to/code-host-only.json  # kinds: TICKET_READ, MR_READ, REVIEW_SWEEP, COMMAND_MAP, INTAKE, ROUTE, MASTER_REVIEW
    # local:                                 # a read that needs no tool may ask a local OpenAI-compatible server instead of the cloud
    #   endpoint: http://127.0.0.1:8080/v1   # blank = off; llama-server, LM Studio and Ollama all serve /v1/chat/completions
    #   model: unsloth/Qwen3.5-9B-GGUF:Q4_K_M   # as the server lists it at /v1/models; one that pushes the machine into swap is too big
    #   timeout: 20s                         # per call; a failed or late call is asked of the cloud once
    #   kinds: [COMMAND_MAP]                 # only COMMAND_MAP reads no tool; the default stays cloud until `promptEval` shows parity
    #   apiKeyEnv: ""                        # the NAME of the variable holding the endpoint's key, never the key; blank: keyless

  # ── The roles ──────────────────────────────────────────────────────────────────────────────────────────────
  # A checker is a headless model that reads a deployed change, read-only, once per deploy; what it finds goes
  # back to the session as a round. One block per role, under `roles`, by the role's id. With a checker on,
  # `DeployCheckJob` asks the session nothing: one check per deploy, never two. Needs the tracker's `doneStatus`
  # and your own MCP for logins. A checker's own options live in its folder, roles/<id>/role.yml; here it is on or off.
  roles:
    # master:               # the arbiter: an unattended reviewer that reads what a task produced before you do.
    #                       # What each mode does and costs: docs/usage.md#the-master.
      # mode: act              # off | judge (reads and writes what it found) | act (also presses the button).
                               # Required: unset or blank refuses the start; quote "off", YAML reads it bare as false.
                               # Three tasks in a row act moved ending badly stop it until you press `act stopped`.
      # brief: roles/master/brief.md # what it judges by: copy roles/master/brief.md.dist to this name and edit it. Relative
                               # to this file. Unset and not copied, the shipped .dist; named and missing, refused
      # model: fable           # reading is the cheap half, so it can run a heavier model than the work does;
                               # blank inherits the agent CLI's. One run per role of the brief, per round;
                               # a `model` column in the brief's role table overrides it for that role
      # mine: [scope, plan, replan, deploy, revert]  # every step that waits on YOU, one list every role reads: ship, deploy + revert
                               # (together), reply, answer, scope (a question before the plan), plan (a task's first), replan (every later
                               # one), repo, lift, review (you pass code review; the Master reads plans only), approve (a request where
                               # `deploy.requireApproval` holds), done (closing a deployed task), merge (jagt's own requests outside a task),
                               # accept (an acceptance verdict disputed twice), or any other verb id (trust, pause, remove-repo, a command).
                               # Required: unset refuses the start; [] hands the Master every verb. Anything not listed the Master may do;
                               # a plan you opened in `plan` mode is always yours. Where the Master cannot take a step mine does not keep,
                               # the task stops `UNOWNED` naming the right, routed as `stopped-unowned`
                               # `reply` keeps replies to people yours (it replaces the retired `codeReview.repliesToPeopleUnasked`);
                               # `approve` is required where `deploy.requireApproval` is true, `lift` where `usageLimits.wakeOnReset` is false
    acceptance:             # checks a deployed change against its ticket on a running environment
      enabled: false        # off: the session checks its own deploy
                            # everything else, environments, model and runner, lives in roles/acceptance/role.yml,
                            # described in role.yml.dist there; written here, it refuses the start

    code-reviewer:          # reads each request's change once per head and posts notes on it; answers review bots; learns from likes
      enabled: true         # on by default, idle while no code host is chosen (`codeHost`); false turns it off.
                            # Where it posts and the largest diff it reads: copy roles/code-reviewer/review.yml.dist to review.yml

    refine:                 # collects what the records say since its last run, for fixes to classes that recur; proposes a decision record, a check or a rule as a request, merging none
      enabled: false        # off: nothing is read; on: one collection per `schedule.intervalHours`
                            # Its project, interval, threshold, homes and replay command: copy roles/refine/refine.yml.dist to refine.yml

    triage:                 # reads each stop once, read-only: who looped, its defect family, whether a lift looks safe
      enabled: false        # off: a stop carries no triage line on its hover; on: one read per stop, charged as the Master's
      # model: haiku        # the model of the read; blank inherits the agent CLI's

  # LEGACY, still read: `master:` with the same keys as `roles.master`. Where `roles.master` is written it wins;
  # unwritten, this stands.
  # master:
  #   mode: judge

  # The role was called `qa`: neither `qa:` nor `roles.qa` is read, and jagt refuses to start while either is written.

  # ── The two ends the tracker drives (EXPERIMENTAL) ─────────────────────────────────────────────────────────
  # `take` turns items at your starting stage into tasks; `close` ends a task whose item reached the stage that
  # says the work landed. Each end asks only for the stage IT reads. Every stage name is YOUR workflow's:
  # nothing here has a default, because a guessed stage starts work nobody asked for.
  # Per poll: one search, then one read per item it has not seen. Labels naming exactly one project place the
  # item; otherwise a routing call OPENS the item and reads it against each project's `about`. A routing call
  # that fails is asked again next poll; only one that read the item and placed it nowhere turns it away.
  # It is also shown where items like it were finished before — only the ones you placed yourself or a deploy
  # confirmed, read off `finished.jsonl`, so it never learns from a guess of its own. With one repository configured there is
  # nothing to choose and nothing is asked.
  tracker:
    mode: "off"           # off | take | close | both. Required: unset or blank refuses the start
    workflow: none        # none | jira | file. Read at startup, unlike everything beside it here
    mcpServer: ""         # the name `claude mcp list` gives the connector of your tracker; blank judges none, so no server marks the board in advance
    file: ""              # `file`: the Markdown checklist jagt reads itself, `- [ ] **ABC-42 — Title**`; `[ ]` is `open`, `[x]` `done`
    assignee: ""          # `take`: the item is yours, spelled exactly as your tracker reports it, case aside
    startStatus: ""       # `take`: the stage an item must stand in before a machine may start it
    projects: []          # `take`: the tracker projects (boards) work is taken from, by key; empty takes from all
    doneStatus: ""        # `close`: the stage that says the work landed; reaching it closes the task
    criteriaField: ""     # the tracker field holding acceptance criteria when it is no part of the description; blank reads none
    intake:
      maxYours: 3         # `take`: no item is started while this many open tasks wait on you; unset has no cap
    screen:
      refusePatterns: []         # `take`: regular expressions, case aside; an item whose text matches one is never taken, its ticket untouched
      allowedAttachmentTypes: [] # `take`: file extensions; set, an item with an attachment of another type is never taken; empty allows all
    everyMinutes: 10      # a task the tracker has not moved is then asked about ever less often,
                          # doubling to twice a day, so a deploy nobody finishes stops costing reads
    # events: what jagt writes to the tracker when a task reaches a moment. The moments are taken,
    # requestOpened, deployed, done and stopped. None is set by default.
    # An event holds `transition`, the status the item moves to, and `comment`, added word for word.
    # `{ticket}` and `{link}` in the comment are filled in. A blank part writes nothing.
    # `mode: draft` keeps the text on the task until you approve it. `mode: post` writes it unasked.
    # Any other mode reads as `draft`. A `done` event in `draft` mode is refused at start:
    # a done task is dropped, so no draft can wait on it.
    # The write goes through `mcpServer`; jagt holds no tracker credential.
    # events:
    #   taken:
    #     transition: "In Progress"
    #     comment: "Taken by jagt"
    #     mode: draft
    #   done:
    #     comment: "{ticket} landed"
    #     mode: post
  jobs:
    custom: []            # each: id (unique), cron (Spring, UTC), prompt (a file beside jagt.yml), tools (read-only MCP tools, `mcp__<server>__<tool>`, a bare `mcp__<server>` its reads);
                          # jagt refuses to start on a blank or repeated id, a cron Spring cannot read or a prompt that is no file
  # It writes what placed an item no label could place to `memory/routing.md`, one rule per line, each with
  # how many items it has placed. Past 60 the least used goes, not the oldest. A rule stops being used when
  # the router changes its mind or when you place yourself an item it had placed elsewhere, and is kept,
  # commented out with the date. Open the file and fix a line: it outranks everything else the router is shown, and you can
  # write rules there before the first item of their kind ever arrives.
```
