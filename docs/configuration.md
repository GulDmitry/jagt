# Configuration

[← README](../README.md)

Everything is in **one file**: `jagt.yml` at the repository root. Without one, jagt starts and the board adds the first project.
To write your own, `cp jagt.desktop.yml.dist jagt.yml`: the starter holds the live keys and their shipped values, no description.
**Every key is described in the reference pages below, and nowhere else**, each with its shipped value; a commented key is off until you write it.
Your copy is gitignored, so comment it freely.
Both `.dist` files validate against a JSON Schema generated from the configuration records in `ConfigReferenceTest`.

One root, `orchestrator:`, holds all of it.

| reference page | keys |
|----------------|------|
| [projects and the code host](configuration/projects-and-code-host.md) | `projects`, `codeHost`, the per-project remote and command keys |
| [platform, viewer and agents](configuration/platform-viewer-agents.md) | `platform`, `multiplexer`, `terminal`, `viewer`, `agent`, `claude`, `worktree`, `archive`, `loopBreaker`, `watchdog` |
| [reads, roles and the tracker](configuration/reads-roles-tracker.md) | `assistant`, `roles`, `tracker` (its two ends), `jobs` |
| [reviews, limits, notifications and the login](configuration/reviews-notifications-board.md) | `codeReview`, `autoReview`, `infraWait`, `usageLimits`, `startupChecks`, `notifications`, `auth`, `server` |

- The sections `projects`, `viewer`, `agent`, `worktree`, `codeReview`, `autoReview`, `tracker`, `loopBreaker`, `conflictStallMinutes`,
  `maxTasks`, `notifications`, `archive` and `roles` are re-read on **every access**, so adding a repository or
  changing `roles.master.mode` needs no restart. Everything else Spring binds **once at startup**.
- An omitted key falls back to the defaults built into `orchestrator-backend/src/main/resources/application.yml`.
- A flag or environment variable (`--server.port=8390`, `LOG_FILE=…`) outranks both files, for one run, but only
  for the keys read once at startup; the re-read sections above are file-only.
- A string takes `${VAR}`, `${VAR:default}` and `${file:/path}` (a mounted secret, one trailing newline cut); then every
  `JAGT__a__b=value` variable sets the key `a.b` (a double underscore per level, camelCase kept, from the document's root:
  `JAGT__orchestrator__conflictStallMinutes`, `JAGT__server__port`). Both hold in the re-read sections and in the keys Spring binds.
  A variable unset with no default refuses the start, naming the key and the variable; a resolved value is never logged.
- `config.json` is no longer read. If one is still lying around, jagt refuses to start and prints the
  `jagt.yml` to write in its place.

## Projects

The only section with no default, and the only one you must write:

```yaml
orchestrator:
  projects:
    widgets:
      path: /work/widget-service
      baseBranch: origin/main
      deployBranch: dev
      labels: [widget, backend]
```

| key | meaning |
|-----|---------|
| `path` | absolute path to the base repository |
| `baseBranch` | where task branches are cut from. **Read-only**: jagt never pushes here |
| `baseByMarker` | a map from a ticket label to a base branch: a task whose ticket carries the label is cut from that branch and its request targets it; the first label that names one wins, and a base typed with `do ABC-42 from <branch>` wins over it. Unset, every task is cut from `baseBranch`; `maxTasks` still caps open tasks, never queues them |
| `deployBranch` | target of `deploy`; omit to disable deploy here. Equal to `baseBranch` is refused |
| `labels` | ticket labels placing an item in this project where `do` names none; a label naming two projects goes to the router |
| `about` | one line saying what this repository is, for placing an item its labels do not; every session's briefing shows it as what that project holds |
| `remote` | the git remote every fetch, push and tracking ref uses: `origin` (default), another name, or `none` for a repository kept on this machine; `none` needs `codeHost: none` |
| `codeHost` | `github` (default), `gitlab`, `command`, `none` or `replay`: what jagt reads this project's deploy pipeline through, `none` also shipping with a push and no request; wins over the top-level `codeHost` |
| `codeHostName` | the code host's name where the remote does not give it, such as a self-hosted GitLab or GitHub Enterprise |
| `codeHostMcpServer`, `tracker.mcpServer` | the exact name the agent CLI lists for the server a seam reads through, case-sensitive, blank by default; only named servers can mark the board ([0318](decisions/0318-an-mcp-server-is-named-on-its-seam.md)) |
| `setupCommand`, `setupMinutes` | an argv run once in every new worktree of the project, after `worktree.copyGlobs` and before the session starts, `{branch}` and `{worktree}` filled; a non-zero exit or `setupMinutes` (20 where unset) fails the start naming the project and the output's tail. Unset, nothing runs |
| `teardownCommand` | an argv run in a task's worktree before jagt removes it, on close, drop or an unwound start, `{branch}` and `{worktree}` filled, within `setupMinutes`. It removes what your setup or session started outside the worktree. A non-zero exit or the limit logs one WARN naming the project, the task and the cause, and the removal goes on. Unset, nothing runs ([0383](decisions/0383-a-teardown-command-runs-before-a-worktree-is-removed.md)) |
| `installCommand`, `installFolders` | an argv run in the project's own checkout, within `setupMinutes`, once for each commit its base branch reaches (the last green one is kept beside `state.json`); `installFolders` names what it fills, cloned into every new worktree before the session starts. A red run fails the start naming the project and the output's tail; a registry answering 401 or 403 marks the board's head instead and stops no start. Unset, nothing runs ([0323](decisions/0323-a-projects-dependencies-install-once-per-base-commit.md)) |
| `companions` | projects every task started on this one also works in, one worktree and one request each; one that is not a project refuses startup |
| `approvedDesign` | a regular expression a ticket label matches in full where the ticket's design is approved: its task starts with no plan gate, whatever autoplan or the opener says. Unset, autoplan decides as before; a pattern that does not compile refuses startup |
| `reproduce` | `true`: a bug task's session reports `outcome=reproduced` or `outcome=not_reproducible` before any code, its flow path, fixtures and steps in `task_notes.md`; `not_reproducible` stops the task as `NOT_REPRODUCIBLE` until your `lift`. Its test environment is an `environments` entry of `roles/acceptance/role.yml`. Unset or `false`: both outcomes are refused |
| `awaitingCommand`, `changeCommand`, `postCommand`, `reviewBots` | `codeHost: command` only: commands printing the open requests awaiting review (`{remote}`) and a request's change (`{request}`) as JSON, and posting a note (`{request}`, `{replyTo}`, the text last); the accounts that are bots, beside the host's own word and the top-level `codeReview.reviewBots` |
| `pipelineCommand`, `retryCommand`, `closeCommand`, `notesCommand`, `loginCommand` | `codeHost: command` only: a command printing `success`, `failed`, `running`, `none` or `unknown` for `{sha}`, exit 70 with `failed` meaning the script died on infrastructure and is retried; one re-running `{pipeline}` (the commit's sha); one closing the request at `{request}`; one printing the ids of its unresolved review notes, one per line (unset, a round with threads is never read as a repeat), or for the code reviewer a JSON array of notes with `id`, `author`, `body`, optional `thread`, `path`, `resolved`, `mine`, `bot`; one the board's `login` opens when any exits 77 (signed out) |

## Choosing models

Start every piece of work on the cheapest setting that can do it. Raise the effort first, the model next.

| work | keys | default | why |
|------|------|---------|-----|
| a task session | `agent.tiers`, a ladder of rungs `{cli, model, effort}` | sonnet at medium, sonnet at high, opus at high | the first rung is the start; a `lift` after a repeated failure moves to the next rung |
| the start rung per ticket type | `agent.routes`, a type mapped to a rung counted from 1 | none: every task starts on rung 1 | a chore needs no heavy start; a bug may |
| the Master | `roles.master.model` | the agent CLI's own | it only reads, so it can run a heavier model than the work does |
| the headless reads | `assistant.model` | haiku | tickets, requests and rounds are mechanical reads |
| a checker | `model` in `roles/acceptance/role.yml` | sonnet | it judges a live change against its ticket |
| the code reviewer | none | the agent CLI's own | its notes are read by a human |

- A rung may name another CLI. Startup refuses a rung whose CLI, model or effort its driver does not accept.
- `agent.model` is gone. A `jagt.yml` that still sets it refuses the start.
- Move the ladder only after a stop shows a repeated failure on a rung. Reasons: [0288](decisions/0288-a-tier-is-a-rung-of-cli-model-and-effort.md).

## What a key does not say for itself

**`data`** is the one folder jagt writes in ([the tree](rules/components.md#the-data-folder)): `~/.jagt/data`,
or an existing `<root>/data` with a state; `jagt.yml` stays outside it.
A task's worktrees are `data/tasks/<task>/worktrees/<project>`.
A project's own `path` is used in place, and the folder holding it must stay writable for `deploy`.

**`worktree.copyGlobs`** is one top-level list for every project, and what makes a fresh worktree buildable.
Widen it to whatever your tests and run configs read, knowing each copy is another copy of a credential in a
sibling directory. `**/` also matches at the repository root, so `**/.env` covers both `app/.env` and a
single-module repo's own `.env`.

**`agent.contextLimit`** (default `150000`, `0` never) sends a prompt to a fresh session of the task when the session's last call
held more tokens of context: every call resends its whole context. A session whose context is unread keeps the prompt.

**`agent.endIdleAtTurnEnd`** (default `false`, the server starter's `true`) ends a session at an idle-by-design status, with no open question and no
draft, when its turn ends; unset, it ends past `agent.cacheLifetime`. A later relay starts a fresh session from `task_notes.md`.

**`sessionMemoryMegabytes`** (default unset) is what one working session takes of the machine's memory limit (the cgroup's `memory.max`):
a session due to start waits while the limit less its use is under it, its card or the head's `start waits for memory` chip naming
why, and begins by itself once the room is there; reviews and reads never wait. Unset, or with no limit (a laptop), nothing waits.
The server starter's `2500` is an estimate until measured in a container.

**`agent.freshStartCap`** (default `10`, below `1` means `10`) bounds those fresh starts per task. Past it no session starts and the task
stops, naming the count; a lift allows as many again.

**`multiplexer`** picks the tool that keeps every agent session running: `tmux` (the code default and the server starter's) or
`herdr` (the desktop starter's).
Startup refuses a herdr whose API protocol is not the one jagt was built against.
Each tool has its own block, `tmux: {command, socket}` or `herdr: {command, home}`.
`viewer.session` names the session either tool runs. tmux reserves `:` and `.` in it.
The kitty viewer's settings sit in `kitty: {command, fontSize}`.

**Renamed keys** still work until release 0.32.0. Startup names each one you still write, once.

| old key | new key |
|---------|---------|
| `sessionHost` | `multiplexer` |
| `tmuxCommand` | `tmux.command` |
| `tmuxSocket` | `tmux.socket` |
| `viewer.tmuxSession` | `viewer.session` |
| `kittyCommand` | `kitty.command` |
| `kittyFontSize` | `kitty.fontSize` |

**Binaries are resolved by bare name** — PATH, then the usual install directories (a GUI-launched process has
no Homebrew on PATH), then inside application bundles. Give an absolute path to pin one; for `editorCommand`
only the launcher is resolved, and the arguments stay yours.

**`server.address`** stays on loopback unless `auth.mode` is `password`: with `none` the board asks for no
password and a wider address refuses the start ([remote access](remote-access.md)). Clients default to
`127.0.0.1` rather than `localhost`, which resolves `::1` first and would cost a refused connection per call.

**`server.publicUrl`** is the address a human opens the board at (a pod's ingress, a mesh name); every link in a banner or
channel message starts with it, and with it blank they name `http://localhost:<port>`. The sessions' own URLs
(mcp, hook, gate) stay on loopback.

**`assistant.mcpConfig` buys determinism, not money** — the figures are in [seams](rules/seams.md). Server
names lose their plugin scope here (`mcp__gitlab__…`, not `mcp__plugin_<x>_gitlab__…`), so an `allowedTools`
list written for the inherited names stops matching. Declare instead of inherit when the servers that can
answer are plugin-scoped or need an interactive login — the command that shows which is in
[Installation](installation.md).

**`assistant.local` is opt-in**, and the server is yours to run: any OpenAI-compatible one, serving `COMMAND_MAP` reads only.
A model that pushes the machine into swap is too big for it.

**`CLAUDE_CONFIG_DIR` is read from jagt's own environment**, not the session's: exporting it in one shell and
starting jagt from another loses the derived path to a session's log.

**`autoReview`** polls every task with an open review request: approval advances it, comments are drafted for
you. **It never posts, pushes or deploys.** One model call per poll.

**`deploy.onApproval`** deploys an approved request once, with the guards of your own `deploy`; off by default,
on in `jagt.server.yml.dist`. The history names the code host as who acted.
**`deploy.requireApproval`** offers `deploy` only once the host approves, never on a reviewed request; off by default,
on in `jagt.server.yml.dist`.

**`startupChecks`.** What is missing is [said at startup, all of it at
once](rules/components.md#what-is-missing-is-said-at-startup-not-at-the-click-that-needed-it). Nothing reaches
the network, so a token that is present but wrong surfaces at the first read instead. Test suites and smoke
scripts pass `false`: what is checked is your machine, and a CI runner is not one. jagt's own files, the
cases, are checked either way.

**`visualize`** draws and stores nothing in jagt: the session writes `task_visual.md` into its worktree, the board
reads it on request, and it goes with the worktree. A small fix gets no picture.
`visualize.diagramCheck` is `mermaid` (default): a plan hand-back answering `visualize` yes is refused while a
Mermaid fence of `task_visual.md` fails Mermaid's own parser. `none` turns the check off.
