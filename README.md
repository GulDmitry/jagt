<h1 align="center">jagt</h1>

<p align="center">
  <b>AI coding-agent session orchestrator</b>
</p>

<p align="center">
  <a href="https://github.com/GulDmitry/jagt/actions/workflows/ci.yml">
  <img alt="CI" src="https://github.com/GulDmitry/jagt/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Java 25+" src="https://img.shields.io/badge/Java-25%2B-orange">
  <img alt="macOS · Linux · Windows" src="https://img.shields.io/badge/macOS-·%20Linux%20·%20Windows-lightgrey">
  <a href="LICENSE"><img alt="Apache 2.0" src="https://img.shields.io/badge/license-Apache--2.0-blue"></a>
</p>

jagt gives each ticket its own AI coding-agent session in its own Git worktree, and you drive every session from one board.
Two agents cannot see or break each other's work. Run it on a desktop or a server. You decide each step, or let an agent decide it.

## Install

### On a desktop

macOS, Linux and WSL:

```sh
curl -fsSL https://github.com/GulDmitry/jagt/releases/latest/download/install.sh | sh
```

Windows, in PowerShell:

```powershell
irm https://github.com/GulDmitry/jagt/releases/latest/download/install.ps1 | iex
```

Both install for your user only, without admin rights, and check the download against its published checksum.
Run `jagt`, then open the board at http://localhost:8290.

### On a server

Name your project in `jagt.server.yml.dist` first: the image bakes it in as the starting `jagt.yml`.

```sh
docker compose up -d --build
```

One container with the board behind a password login: [docs/server.md](docs/server.md).

## Key features

```mermaid
flowchart LR
    you(["👤 you"]) -- "board: do, ship, deploy" --> jagt["<b>jagt</b><br/>tasks · flow · Master"]
    you -- "types in the agent's window" --> s
    jagt -- "spawns, relays, reads" --> s["<b>agent sessions</b><br/>in herdr or tmux"]
    jagt -- "cuts, deploys, reverts" --> wt[("<b>git worktrees</b><br/>one per task")]
    s -- "MCP: status" --> jagt
    s -- "code, own branch" --> wt
    s -- "MCP" --> host["code host · tracker"]
    s --> model["model API"]
```

jagt holds no credential. The agent CLI's own MCP reads the code host and the tracker.
git is the one outside system jagt drives itself, and only `deploy` and `revert` write a shared branch.

- **Several tickets at once.** Each in its own worktree and branch: agents never trip over each other or your base branch.
- **You look only when it needs you.** Questions, stalls and crashes are flagged and ranked by whose move it is, with a banner.
- **Review comments answered for you.** Each thread is fixed, declined with a why, or asked; replies are drafted for you to read first.
- **A red pipeline goes back by itself.** The session fixes it; a failure the host blames on infrastructure is re-run.
- **A reviewer before you read.** The Master judges every round by your brief. In `act`, the default, it ships, and your word overrules it.
- **Nothing reaches a shared branch without you.** The Master pushes a task's branch and opens its request. Only your deploy merges.
- **Done means checked.** jagt runs the plan's acceptance probes itself and refuses a hand-back without a valid spec change.
- **Tickets in, tickets out.** A ready ticket can open a task and a done one close it, through your own MCP; jagt holds no token.

Everything jagt does, one line each and linked to its spec: [Features](docs/features.md).

Eight architecture principles, each with the file that holds it: [Architecture principles](docs/principles.md).

## The session, and you

| the agent session | you |
|---|---|
| reads the ticket, writes the code, runs your tests | look at the live diff — `code` |
| leaves **everything uncommitted** | `ship` — the first commit and push there is |
| fixes the CI failures and the comments, drafts every reply | read the drafts — `replies` — then `ship` |
| touches no shared branch and no other task | `deploy`, then `done` |

## With the Master, and without

The Master: a model reading every round before you, by the roles in its brief.

| | `off` | `judge` | `act` — the default |
|---|---|---|---|
| a round handed back | you read it | read first; not ready goes back to the session | the same, and a ready one is shipped |
| a session's question | waits for you | waits for you | answered as you would |
| split-off work | yours to open | yours | opened |
| `deploy` | yours | yours | yours, or once green when `mine` leaves it out |
| costs | nothing | one heavy read per role, per round | the same |

In `act` a task reaches you ready to deploy; `roles.master.mine` keeps any step or verb yours, `[scope, plan, replan, deploy, revert]` unset.

## First run

After the [install](#on-a-desktop), `jagt` starts the board on your machine.
It needs no `jagt.yml` and no project to start: you add the first project from the board.
Building from source instead: [Installation](docs/installation.md#build-from-source).

### 1 — check MCP access

jagt reads tickets and review rounds through a **headless** Claude Code call on *your* MCP servers; one behind
an interactive login, or from a plugin, does not answer it, though `claude mcp list` says "connected":

```sh
cd "$TMPDIR" && claude "Name your MCP tools for <your tracker> and <your code host>, or say NONE." -p
```

`NONE` means jagt cannot read a ticket yet; [Installation](docs/installation.md#mcp-access-comes-first) has the fix.
No tracker: skip this step. `tracker.workflow: none` is the default, and a task is then your own words.

### 2 — name one repository

Open **http://localhost:8290** and press **+ add a project** (or use the `project` verb).
It writes the entry into `jagt.yml`, with no restart.
The repository needs a fetched remote, `origin` unless `remote` names another.
`remote: none` keeps it on this machine, with `codeHost: none` and a local `baseBranch`.
You can write the entry by hand instead: [Configuration](docs/configuration.md#projects), where `worktree.copyGlobs` is also explained.
On a server, name it in `jagt.server.yml.dist` before the first build ([docs/server.md](docs/server.md)).

### 3 — decide on the Master

It judges by `roles/master/brief.md.dist` until you copy it to `roles/master/brief.md` —
[what each mode gives](#with-the-master-and-without).
Sessions are told each step by `roles/session/brief.md.dist` until you copy it to `roles/session/brief.md`,
and sent each one where `roles/session/cases.md.dist` has a case for it until you copy that to `roles/session/cases.md`.
The Master presses a verb only where `roles/master/cases.md.dist` has a case, until you copy that to `roles/master/cases.md`.
An installed jagt keeps these files in its install folder: [Installation](docs/installation.md#where-an-installed-jagt-keeps-things).

The code reviewer is on too: it reads requests and posts notes once a code host is chosen;
[what it does](docs/usage.md#the-code-reviewer). `roles.code-reviewer.enabled: false` turns it off.

### 4 — start a task

**New task** (key `t`): a ticket key or URL in Ticket; or leave Ticket empty, pick a project
and say what to do. It starts an agent session in herdr or tmux at once, and a session costs tokens.
If a start fails, jagt refuses with the **whole** list, each line naming the key that fixes it.

## What you keep

- **Nothing is written into your project's tracked files** — no git hook, nothing to uninstall.
- Sessions live in herdr or tmux and the state is one JSON file, so restarting the backend loses nothing; a reboot
  costs the windows, and `focus` re-enters each session where it left off.
- Optional on macOS: `supervisor: launchd` in `jagt.yml`, then `supervise` on the board keeps the staged jar running; `restart` starts a rebuilt one.
- **Four things cost a model call**: a ticket, a merge request, a review round, a `⌘K` sentence.
- The board asks for no password and can deploy, so it stays on `127.0.0.1`.

It does not run your CI.

## Documentation

| | |
|---|---|
| [Specification](openspec/specs/README.md) | what jagt does, one capability per row, each linked to its requirements |
| [Architecture principles](docs/principles.md) | the eight rules that shape jagt, and where each is held |
| [Agent work](docs/agent-work.md) | how a coding-agent session spends fewer tokens: each practice with the figure that proved it |
| [Installation](docs/installation.md) | the installed layout, every technology, per platform, building from source |
| [Usage](docs/usage.md) | the board, every command, the review loop, the HTTP API |
| [Configuration](docs/configuration.md) | where a setting goes, and what outranks what |
| [Add a language](docs/languages.md) | translate the board: one catalog file, no rebuild |
| [Remote access](docs/remote-access.md) | the board from a phone or another device, over your own private network |
| [Troubleshooting](docs/troubleshooting.md) | symptom → cause → fix |
| [Development](docs/development.md) | test suites, CI, running the Linux suite from a Mac |
| [Architecture](ARCHITECTURE.md) | the code map: what kinds of thing jagt has, and where a new one goes |
| [C4](docs/c4.md) | the same, drawn: containers, and one verb end to end |
| [Threat model](docs/threat-model.md) | the web surface: assets, actors, entry points, STRIDE, ASVS |

## License

[Apache 2.0](LICENSE); a redistribution keeps [`NOTICE`](NOTICE).
