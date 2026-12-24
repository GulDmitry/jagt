# Keys: platform, viewer and agents

[← configuration](../configuration.md)

Every key below shows its shipped value and what it means. A commented key is off until you write it.

```yaml
orchestrator:
  # ── Platform ───────────────────────────────────────────────────────────────────────────────────────────────
  containers: docker-compose # docker-compose | none. `docker compose down -v` for each Compose project started inside a task's worktree, run as it is removed
  supervisor: none         # none | launchd. `launchd` (macOS): the board's `supervise` has the machine keep the staged jar running and restart it on exit; `restart` starts the new jar
  # platform: linux        # macos | linux. Detected from the machine; set only to override, refused when it is not what the machine reports
  archive:
    maxMegabytes: 20       # `archive/` beside state.json, what `done` keeps; past it the oldest snapshots go first
    # retentionDays: 30    # unset: a `done` keeps no session log. Set: it copies each into its snapshot and the byte bound spares
                           # a snapshot younger than this; both cannot hold, the snapshot stays and one ERROR line says so (at least 1)
  loopBreaker:             # stops a task jagt suspects it is looping on, whoever asked; your `lift` or the Master's resumes it
    stalledRounds: 3       # rounds relayed running that brought no new note and left the same job failing (at most 19)
    ships: 4               # ships within autoReview.windowHours whose round brought no new note;
                           # the next one jagt would press unasked stops the task
    rounds: 3              # rounds of one step sent back running in 24h: a red verification or probe, a not-ready
                           # plan or round, counted while it answers an unchanged report; the next one stops the task (at most 19)
    perHour: 20            # unattended moves (Master, auto-review, tracker) of one task in an hour; the next one stops it (at most 49)
  conflictStallMinutes: 20 # in act, a deploy conflict its session was handed whose worktree has not changed this long:
                           # you get one banner, and the card says how many paths are unmerged, where, since when
  maxTasks: 50            # open tasks at once; the next `do` is refused until one is done
  sessionMemoryMegabytes: 2500  # unset: no start waits. Set: a session starts only while the cgroup memory limit less its use fits this
  onStop: keep            # keep | end. `end` (a server): stopping jagt ends every live session as gone, windows closed;
                          # `keep`: sessions outlive a restart
  keepAwake: none         # none | true. `true`: the machine stays awake while the Master acts, auto-review polls or `take` runs; `none` holds nothing
  # releaseFeed:           # an installed jagt (jar under `versions/<v>/`) keeps a newer release, checksum-verified, beside the running one; `current` never changes
  #   kind: github         # github | none. `none` looks for no release
  #   url: https://github.com/GulDmitry/jagt/releases   # the feed the installers read
  #   autoUpgrade: false   # true: switch to a kept release once no agent session is up, then exit 75; launcher only
  logging: file            # file | console. `console`: every line, the Master's included, is one ECS JSON object on stdout and no log file is written (a container); `file`: the files under logs/
  # telemetry:
  #   kind: none           # none | otlp. `otlp`: one OTLP/HTTP JSON log record per task state change and per check run; the endpoint and headers come from OTEL_EXPORTER_OTLP_ENDPOINT and OTEL_EXPORTER_OTLP_HEADERS, never from this file
  #   fields: []           # the only facts an event holds, from taskId, ticketKey, project, state, check, result, durationMs, tokens, cost; empty: name and time alone
  interactionLog: true    # what you press on the board, to `interactions.jsonl` beside state.json; 1 MB, one `.1`
  # terminal: kitty       # kitty | ghostty | none: the viewer; ghostty is macOS only and needs Ghostty 1.3 or newer; `none` opens no window, needs no kitty and `focus` names this key
  # kitty:
  #   command: kitty      # if the binary is not on PATH
  #   fontSize: 13        # blank keeps kitty.conf's own
  multiplexer: herdr      # herdr | tmux: what keeps every agent session running; herdr is this starter's choice (tmux the code default); startup names herdr.command when the binary is missing or speaks another API protocol
  # tmux:
  #   command: tmux       # a bare name is resolved on PATH and in the usual install dirs
  #   socket: jagt        # a named tmux server (-L): jagt's sessions stay apart from yours; empty = the default server
  # herdr:
  #   command: herdr      # a bare name is resolved on PATH and in the usual install dirs
  #   home: ~/.config/herdr   # the folder holding herdr's sessions/<name>/herdr.sock; empty = ~/.config/herdr
  # notifier: desktop     # desktop | none: banners through the platform's notifier; `none` shows no banner, startup says so
  # terminalNotifierCommand: terminal-notifier   # macOS: clickable banners; falls back to osascript
  # notifySendCommand: notify-send               # Linux: the libnotify sender

  # Any CLI launcher; the worktree path is appended. NOT `open -a`, which activates the app but opens nothing.
  # editor: cli           # cli | none: `none` opens no editor, and `open` and `diff` name this key
  # Unset, `code` opens the board's Code tab alone; set, it also launches the editor.
  # editorCommand: ["idea"]
  # editorDiffCommand: ["idea", "diff"]   # optional; two paths are appended: <left> <right>
  # Unset, a compare is refused naming this key. Any folder-diff launcher works: ["meld"], ["idea", "diff"], ["bcompare"].
  # `code --diff` compares two files, not folders: beside VS Code (editorCommand: ["code"]) pick another launcher.

  # ── The viewer ─────────────────────────────────────────────────────────────────────────────────────────────
  viewer:
    session: jagt         # the session's name, in tmux or herdr; tmux reserves ':' and '.', so a name carrying either is refused at startup
    viewMode: shared      # shared | tab-per-task
    keepViewer: true      # keep the agents window open after the last task closes

  # ── The agents ─────────────────────────────────────────────────────────────────────────────────────────────
  agent:
    # cli: codex          # claude | codex | opencode (stub, replay: test runs); read at startup, unlike the two below. A Codex worktree runs
    #                     # against its own CODEX_HOME, so your ~/.codex servers are not there.
    models: []            # the names a session may be told, replacing the CLI's own list; empty keeps it (Codex has none)
    tiers:                # rungs, lowest first: the start, then each lift; choice: docs/configuration.md#choosing-models
      - {cli: claude, model: sonnet, effort: medium}
      - {cli: claude, model: sonnet, effort: high}
      - {cli: claude, model: opus, effort: high}
    # routes: {chore: 2}  # a ticket type to its start rung, from 1; docs/configuration.md#choosing-models
    cacheLifetime: 1h     # idle past this, a prompt goes to a fresh session; 0: never (a local model)
    endIdleAtTurnEnd: false  # true: a session at an idle-by-design status ends when its turn ends, not after cacheLifetime; its CLI and language servers stop
    contextLimit: 150000  # a prompt to a session whose last call held more tokens of context goes to a fresh session; 0: never
    freshStartCap: 10     # fresh starts for the context limit one task takes before it stops and asks you; below 1: 10
    notesEvery: 30m       # task_notes.md older than this at a turn end: the session rewrites it once; 0: never
    submitWait: 700ms     # a nudge left in a window's input gets Enter again after this wait, three times at most; 0: no wait
    draftPoll: 1s         # a nudge waits for the human's line in a window, looking again this often; 0: no wait
    commandHang: 1h       # a shell command the agent started runs this long with no sign of life, then the card reads NEEDS YOU naming it; 0: never
    probeSeconds: 600    # how often every running session's liveness is probed
    sandbox:              # true: a session's shell writes only in its task's worktrees, /tmp, the user's temp dir and the tool caches;
                          # a write beyond asks you in the session's window. Claude's sandbox then lets only its web proxy out, which
                          # a JVM build (Gradle, Maven) does not use: it cannot reach the network
      enabled: false      # off: it writes wherever the agent CLI's own rules let it. Linux needs bwrap and socat when true
    #   allowWrite: []    # added to those, e.g. ~/www/specs; the Master's reads read them too, sandbox on or off
    #   excludedCommands: []   # run outside it beside git's remote verbs and ssh, e.g. "~/bin/db-tunnel *"
    #   allowedDomains: ["*"]  # the hosts Claude's web proxy lets through, the whole list; unset: every host; []: none
    #   outsideAllowed: true   # false: a session cannot ask to run a command outside the sandbox
    #   weakNetwork: true      # false: the OS trust store stays closed to the session, so a TLS client needing it, kubectl, fails
    # autoplan:           # a session plans first, unasked, when its task is large or unclear; the plan says why
    #   enabled: false
    #   files: 30         # "large": it changes more files than this
    visualize:            # a session sketches a task worth a picture in task_visual.md: ASCII for a screen, Mermaid
                          # for the backend; the board's Files tab shows it
      enabled: true       # unset: off
      # diagramCheck: mermaid   # a plan hand-back is refused while a Mermaid fence of task_visual.md does not parse;
                          # none: no check
    # diagnose:           # a session diagnoses a bug from facts and a control before it reads code for a cause
    #   enabled: false

  claude:
    command: claude       # also used by the headless reads, which stay Claude whichever agent runs the tasks
    # mcpConfig: /path/to/servers.json   # a session loads jagt's server and these alone, none of yours
    outputStyle: ""       # a Claude output style to start every sub-agent with; read at startup
    # disabledPlugins:    # Claude plugin ids, off for sessions and for reads that inherit your servers
    #   - jdtls-lsp@claude-plugins-official
  # codex:
  #   command: codex
  # opencode:           # agent.cli: opencode; no sandbox, so agent.sandbox.enabled must stay false
  #   command: opencode
  #   endpoint: ""      # an OpenAI-compatible base URL, e.g. http://127.0.0.1:8080/v1; blank: your own OpenCode config picks the model
  #   model: ""         # the model name that endpoint serves; required with an endpoint
  #   apiKeyEnv: ""     # the NAME of the environment variable holding the endpoint's key, never the key; blank: keyless
  #   reads: {acceptance: qwen-4b}   # roles whose read runs on OpenCode at the endpoint; master = the round reads; blank model = model

  # What a session is told at each step jagt sends it: roles/session/brief.md.dist; copy it to roles/session/brief.md to edit a step.
  # When jagt may send each step: roles/session/cases.md.dist; copy it to roles/session/cases.md to edit a case.
  # When the Master may press a verb: roles/master/cases.md.dist; copy it to roles/master/cases.md to edit a case.

  watchdog:
    staleAfter: 5m        # silence before an "agent stopped" alert; a hook report needs no wait

  # Pre-approved in every session: a ship's request and its replies write to the code host, which the auto-mode
  # classifier may refuse otherwise. One comma-separated line; never a merge tool, the base branch is read-only.
  # agentAllowedTools: mcp__your-gitlab-mcp__save_merge_request, mcp__your-gitlab-mcp__save_note

  worktree:
    copyGlobs: ["**/.env"]   # gitignored files carried from the base repository into every fresh worktree
```
