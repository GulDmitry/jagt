# server-environment Specification

## Purpose
Holds jagt's image, the organisation's image and the server setup; read it before changing the image or a server volume.

## Requirements
### Requirement: jagt's image carries no project toolchain
jagt's image SHALL hold jagt, git, tmux and herdr, and no compiler, runtime or agent CLI of a project. An organisation builds its own image
`FROM` it, adding its projects' toolchains (`examples/agent-image.Dockerfile`); sessions run in that image.
#### Scenario: The shipped image, an organisation's image
- **WHEN** a session runs in jagt's image with nothing added
- **THEN** no project toolchain is present, and a check needing one fails naming the missing tool
- **WHEN** an image built `FROM` jagt's adds a toolchain
- **THEN** every session started from it has that toolchain on its path
### Requirement: A session checks its work in its own image
A session's compile, unit tests and lint SHALL run in the image the session itself runs in, against its worktree: the inner loop.
#### Scenario: A failing unit test
- **WHEN** a session changes code in its worktree and runs the repository's unit tests
- **THEN** they run in the session's container and report in seconds, before any push or deploy
### Requirement: Acceptance is the outer loop on a server
`jagt.server.yml.dist` SHALL enable the acceptance role, which checks the deployed environment against the ticket
([`acceptance`](../acceptance/spec.md)). It does not replace the inner loop.
#### Scenario: A change deployed
- **WHEN** a task's change is deployed and the server's `jagt.yml` is the shipped one
- **THEN** the acceptance role checks the environment once per deploy
### Requirement: jagt starts no container runtime
jagt SHALL NOT start a docker daemon, and SHALL NOT mount or reach the host's docker socket, for a session or a check.
#### Scenario: A session needs containers
- **WHEN** a repository's checks need a container runtime
- **THEN** jagt provides none; the check is the pipeline's or the deployed environment's
### Requirement: A repository names its own tool versions
A repository's version file (`.tool-versions` or `mise.toml`) SHALL decide its tool versions, resolved by the image's version manager.
Two repositories in one image so use different versions.
#### Scenario: Two repositories
- **WHEN** one repository's version file names Java 17 and another's names Java 21
- **THEN** a session in each runs its own version, with nothing changed in the image
### Requirement: A project's commands name programs the image has
A start SHALL resolve the first word of every project's `verifyCommand`, `setupCommand` and `installCommand`.
A program not found SHALL be one mark on the board's head, and jagt keeps running.
The mark SHALL name the project, the program and `Extend the image (docs/server.md)`.
It SHALL end on the first read that finds the program.
A program containing `/` SHALL NOT be checked.
An absent command SHALL be no mark.
#### Scenario: A verify program the image lacks, no command
- **WHEN** a project's `verifyCommand` starts with a program the image lacks, and you start jagt
- **THEN** the board's head names the project and the program and tells to extend the image, and jagt keeps running
- **WHEN** a project sets none of the three
- **THEN** the head says nothing about it
### Requirement: An MCP config file the container lacks is a mark on the board's head
A start SHALL read every file named by `claude.mcpConfig`, `assistant.mcpConfig` and `assistant.mcpConfigByKind`.
A file missing or unreadable SHALL be one mark on the board's head naming the key and the file, and jagt keeps running.
The mark SHALL end on the first read that finds the file.
An empty value, or a value holding the JSON itself, SHALL be no mark.
#### Scenario: A config file the container lacks
- **WHEN** `claude.mcpConfig` names a file the container lacks, and you start jagt
- **THEN** the board's head names the key and the file, and jagt keeps running
### Requirement: The image seeds the agent's folder on every start
When `JAGT_AGENT_SEED` and `JAGT_AGENT_HOME` are set and the seed folder exists, the entrypoint SHALL copy the seed over
`JAGT_AGENT_HOME` before jagt starts. Settings, MCP config and plugins SHALL be replaced; other files there SHALL be kept.
#### Scenario: A restart on a volume
- **WHEN** the container restarts with HOME on the volume and a seed folder baked in the image
- **THEN** the agent's settings and plugins are the image's, and its conversations and logins are unchanged
### Requirement: The image sizes jagt's JVM for a shared pod
The image SHALL start jagt's JVM with the options in `JAGT_JAVA_OPTIONS`: a heap of at most a quarter of the container's memory,
a serial collector, exit on an out-of-memory error, and a heap dump under `/data/dumps`.
The environment SHALL override the variable. Programs a session starts SHALL NOT receive the options.
#### Scenario: The image's default, an override
- **WHEN** the container starts with `JAGT_JAVA_OPTIONS` unset
- **THEN** jagt's JVM runs with the image's options
- **WHEN** the container starts with `JAGT_JAVA_OPTIONS` set
- **THEN** jagt's JVM runs with that value alone
### Requirement: The server starter sits behind a TLS ingress
`jagt.server.yml.dist` SHALL set `server.forward-headers-strategy: native`, `server.servlet.session.cookie.secure: true` and
`server.servlet.session.timeout: 30m`. `examples/kubernetes.yml`'s Ingress SHALL carry a `tls` block for its host with a Secret of its own.
#### Scenario: A login behind the ingress, an idle board
- **WHEN** the ingress ends TLS and forwards `X-Forwarded-Proto: https` and `X-Forwarded-For`
- **THEN** redirects keep `https`, the session cookie is Secure, and a login's peer address is the client's
- **WHEN** a login is idle for 30 minutes
- **THEN** its session ends and the next request lands on the login page
### Requirement: The acceptance flows name a program the image has
The program read SHALL also resolve the first word of an enabled acceptance role's `flows.command` while its `flows.driver` is playwright.
A program not found SHALL be one mark on the board's head naming the role, the program and `Extend the image (docs/server.md)`.
It SHALL end on the first read that finds the program.
#### Scenario: A flows program the image lacks, flows off
- **WHEN** acceptance's driver is playwright and its `flows.command` starts with `npx`, which the image lacks
- **THEN** the board's head names the role and the program and tells to extend the image
- **WHEN** acceptance's `flows.driver` is none
- **THEN** the head says nothing about its command
### Requirement: The agent's home is on the volume
The image SHALL set `HOME` to `/data/home`, created at every start, so a session's conversation and login outlive the container.
#### Scenario: A pod is replaced
- **WHEN** the pod is deleted and a new one starts on the same volume
- **THEN** a revived session finds its conversation under `HOME`
### Requirement: The configuration is on the volume
The image SHALL read and write `jagt.yml` at `/data/jagt.yml`.
A start finding no file there SHALL copy the image's `jagt.server.yml.dist` to it; a start finding one SHALL leave it alone,
unless `JAGT_CONFIG_FROM_IMAGE` is `true`: then every start SHALL copy the image's file over it, with no key merged.
#### Scenario: A project added, then a recreate
- **WHEN** a project is added from the board and the container is recreated on the same volume
- **THEN** the project is still in `jagt.yml`
#### Scenario: A first start, with or without an upgrade
- **WHEN** the volume holds no `jagt.yml`
- **THEN** the image's starter is copied there
- **WHEN** the volume holds no `jagt.yml` and one is mounted at `/app/jagt.yml`
- **THEN** the mounted file is copied there instead of the starter
#### Scenario: Image wins, or the volume
- **WHEN** `JAGT_CONFIG_FROM_IMAGE` is `true`, a new image changes a key and the pod restarts on the same volume
- **THEN** the volume's `jagt.yml` is the new image's file and jagt runs with the new key
- **WHEN** `JAGT_CONFIG_FROM_IMAGE` is unset or `false` and the pod restarts on a volume holding a `jagt.yml`
- **THEN** the volume's file is kept as it was
### Requirement: A start creates the temporary and cache folders on the volume
The entrypoint SHALL create `TMPDIR` and `XDG_CACHE_HOME` before jagt starts when either lies under `ORCHESTRATOR_DATA`.
A folder outside it SHALL be left alone.
#### Scenario: An empty volume
- **WHEN** the container starts with `TMPDIR=/data/tmp` and the volume is empty
- **THEN** the folder exists before the JVM starts
### Requirement: A plugin server needing a browser login is switched off, or marked
`claude.disabledPlugins` SHALL also be handed to every headless read that inherits the agent's own servers, as
`enabledPlugins: {"<id>": false}`; a read with pinned servers loads those alone and is handed nothing.
The servers a seam names SHALL be probed every ten minutes; a named one not connected SHALL be the head's MCP mark.
#### Scenario: A read inherits the servers
- **WHEN** `disabledPlugins` names `acme-tracker@market`, no MCP config is pinned and a read starts
- **THEN** the read loads no server of that plugin
#### Scenario: A server needs a login, its plugin is disabled
- **WHEN** `tracker.mcpServer` names `acme tracker`, the probe finds it needing authentication and no read has failed
- **THEN** the head names the tracker seam, `acme tracker` and its status
- **WHEN** `acme-tracker@market` is in `disabledPlugins`, no seam names it and the probe lists `plugin:acme-tracker:tracker` needing authentication
- **THEN** the head shows no mark for it
### Requirement: A pod's OAuth MCP server signs in by the pasted redirect URL
The MCP mark's login window SHALL take the redirect URL a browser failed to load as one typed line, unchanged; no network path opens.
#### Scenario: The callback cannot reach the pod
- **WHEN** `acme tracker` needs authentication and its redirect to `localhost` fails in the person's browser
- **THEN** that URL, pasted under the login window, reaches the CLI unchanged and the server connects
### Requirement: A fresh agent home starts past the first-run setup
Provisioning a worktree SHALL set `hasCompletedOnboarding` to true in the agent's `.claude.json`, keeping every other key.
A window still showing a phrase of the runtime's `first-run-prompt` SHALL be reported as waiting on the first-run setup.
#### Scenario: An empty volume
- **WHEN** a task starts and the agent home has no `.claude.json`, or one without the key
- **THEN** the key is true, the other keys are kept, and the session is briefed with no key press
#### Scenario: A first-run picker still shows
- **WHEN** a session's window shows the first-run picker
- **THEN** the session is reported as waiting on the first-run setup
### Requirement: The image keeps its tmux across a jagt restart
The shipped image SHALL run an init as PID 1 and jagt under a relaunch loop.
When a signal kills jagt's process, the loop SHALL start it again and the container's tmux server SHALL keep running;
any other exit SHALL end the container with jagt's exit code.
A termination signal to the container SHALL stop jagt and the loop promptly.
#### Scenario: The JVM dies, exits or is stopped
- **WHEN** jagt's JVM inside the container is killed while a session's tmux window is open
- **THEN** jagt starts again in the same container and the window is still listed
- **WHEN** jagt's JVM exits with a code of its own, a failed start included
- **THEN** the container exits with that code and its restart policy decides what follows
- **WHEN** the container receives SIGTERM
- **THEN** jagt stops and the container exits without the loop starting jagt again
### Requirement: A session that stopped working ends at its turn's end on a server
`jagt.server.yml.dist` SHALL set `agent.endIdleAtTurnEnd` to true.
With it true, a session that [`runtime`](../runtime/spec.md) ends once cold SHALL end when its turn has ended, the cache lifetime not awaited.
#### Scenario: A turn ends on a server
- **WHEN** `agent.endIdleAtTurnEnd` is true and a REVIEW_PENDING session's turn has ended
- **THEN** its window is closed and its worktree's processes are reaped
#### Scenario: A turn still runs on a server
- **WHEN** `agent.endIdleAtTurnEnd` is true and a REVIEW_PENDING session's turn still runs
- **THEN** the session is left running
### Requirement: The server starter runs its sessions in herdr
`jagt.server.yml.dist` SHALL set `multiplexer: herdr`. The base image SHALL install herdr at the pinned release v0.9.5 from the asset
`herdr-linux-x86_64` or `herdr-linux-aarch64`. It SHALL fail the build where the asset's SHA-256 digest differs from the one GitHub lists.
herdr's sessions SHALL live under `HOME` on the volume, and its server SHALL keep running across a jagt restart as tmux's does.
#### Scenario: The server starter runs its sessions in herdr
- **WHEN** the image starts with the server starter
- **THEN** every task's session is a herdr tab and survives a jagt restart
#### Scenario: The pinned base holds herdr
- **WHEN** the image suite builds the app image on its pinned base **THEN** it refuses an image with no `herdr` or `tmux` on PATH
### Requirement: A start waits for the memory of one more session on a server
`orchestrator.sessionMemoryMegabytes` SHALL be the memory one working session is expected to take; `jagt.server.yml.dist` sets it,
an estimate until measured. A session due to start SHALL wait while the cgroup memory limit less its use is under that size,
its card naming why; reviews and reads still run. Unset, or with no limit, no start waits.
The use SHALL leave out inactive page cache.
A start the gate let pass SHALL count as one session of memory used for two minutes, an estimate of its settling.
A start held for memory SHALL run from its own job once one more session fits, task or none.
A session whose memory wait a restart cut SHALL start on its task's first read.
#### Scenario: A start waits for memory
- **WHEN** the limit less the use is under one session's size and a task is due to start, or to start fresh
- **THEN** no session starts, its card or chip says it waits for memory, and its record ends once the memory has room
- **WHEN** the limit fits one session and two starts come in one tick **THEN** the second waits
- **WHEN** the use read holds 256 MB of inactive page cache **THEN** the use is 256 MB lower
- **WHEN** jagt restarts while ABC-42's fresh start waits for memory
- **THEN** its first read starts the session, or waits again with the card saying so
