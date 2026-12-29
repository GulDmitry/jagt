# board-security Specification

## Purpose
Holds the board's login, origin checks and headers against a hostile peer; read it before changing auth or a public path.

## Requirements

### Requirement: The board answers with a Content-Security-Policy of its own origin
Every response of the board SHALL carry a `Content-Security-Policy` that loads script, image, font, frame and connection from the
board's own origin only. A board page SHALL run no inline script but its import map, which the policy admits by hash; the vendored
editor and diagram libraries inject style, so `style-src` also admits inline style, and the favicon dot is a `data:` image.
#### Scenario: A page asks for a foreign script
- **WHEN** the board answers any request
- **THEN** its `Content-Security-Policy` names `'self'` for `default-src` and `script-src`, no `unsafe-eval` and no host

### Requirement: Headers, cookies and transport are set for a hostile network
The board's CSP SHALL name its origin; the server starter SHALL set a secure cookie, session timeout and forwarded headers, the Ingress a tls block.
#### Scenario: A response leaves the board
- **WHEN** any response leaves the board **THEN** `BoardAssetsTest` and `BoardVendorLoadTest` hold the policy and the vendored files
#### Scenario: A server is started behind TLS
- **WHEN** the server starter or the Ingress is read **THEN** `ServerStarterTest` and `KubernetesManifestsTest` hold the cookie, timeout and tls block

### Requirement: The owner logs out
`orchestrator.auth.mode` `password` or `oidc` SHALL end the session on `POST /logout`, which carries the page's Origin like every write,
and delete its cookie. The gear menu SHALL offer `log out` only on a board behind a login (`login` of `GET /api/session`); it replaces no mark.
#### Scenario: Logout
- **WHEN** the owner logs out
- **THEN** the session is invalidated and the next request lands on the login page
#### Scenario: A board with no login
- **WHEN** `auth` is `none`
- **THEN** the gear menu offers no `log out`

### Requirement: A login returns only to a page
A login SHALL return only to a page the logged-out browser navigated to: a `GET` outside `/api/**` with `Sec-Fetch-Mode: navigate` or
`Sec-Fetch-Dest: document`, or, without those headers, an `Accept` preferring `text/html`; else it lands on `/`.
#### Scenario: A static asset before the login
- **WHEN** a logged-out browser's `GET /favicon.ico` with `Accept: image/*` is refused and the owner logs in
- **THEN** the browser lands on `/`, not on `/favicon.ico`
#### Scenario: A refused call before the login
- **WHEN** a logged-out board's `POST /api/interactions` is refused and the owner logs in
- **THEN** the browser lands on `/`, not on `/api/interactions`

### Requirement: A peer that guesses the password is backed off
In `password` mode a peer address that failed the password `orchestrator.auth.backoff.failures` times (`5`) SHALL be refused.
Its `POST /login` answers 429 with `Retry-After` for `orchestrator.auth.backoff.duration` (`5m`), the right password included.
A success clears the peer's count; a failure older than the duration is forgotten.
The count is in memory and keeps `orchestrator.auth.backoff.peers` (`10000`) addresses at most, the least recently seen dropped.
#### Scenario: The limit is reached
- **WHEN** a peer fails the password 5 times
- **THEN** its next login is refused 429, whatever password it sends, until 5 minutes passed
#### Scenario: A backed-off login names the wait
- **WHEN** a backed-off peer posts `POST /login`
- **THEN** the answer is 429 and carries `Retry-After` with the seconds left
#### Scenario: Another peer
- **WHEN** one peer is backed off
- **THEN** a login from any other address is judged on its password alone

### Requirement: Every login is one structured line
A login, `password` or `oidc`, SHALL write one line: `login succeeded` at INFO, `login failed` at WARN with its `cause`, each with `peer` and `mode`,
never the name or password sent. A backed-off attempt writes `login refused` with `peer` and `cause`.
#### Scenario: A wrong password
- **WHEN** a peer sends a wrong password
- **THEN** one `login failed` line names its address, `mode=password` and the cause

### Requirement: Metrics and build info answer the owner
`/actuator/metrics` and `/actuator/info` SHALL answer a logged-in owner and refuse every other caller; neither is a public path.
`metrics` SHALL carry the JVM's and `http.server.requests`; `info` SHALL carry the build version.
The board's title SHALL name that version in its hover.

#### Scenario: The owner reads the numbers
- **WHEN** the owner is logged in and asks `/actuator/metrics` and `/actuator/info`
- **THEN** metrics list `jvm.memory.used` and `http.server.requests`, and info holds `build.version`

#### Scenario: Nobody is logged in
- **WHEN** a caller with no login asks `/actuator/metrics` or `/actuator/info`
- **THEN** it is refused

#### Scenario: The board's title
- **WHEN** the owner hovers the board's title
- **THEN** the hover reads `jagt` and the running version

### Requirement: Management is exposed as little as possible
Only the health probes SHALL be public, metrics and build info SHALL answer the owner, a secret SHALL be named by its environment key.
#### Scenario: A secret reaches a log
- **WHEN** a log line would carry a password, a secret or a token
- **THEN** `LogbackTargetTest` and `failure-cause-from-message` hold the log shape; no secret key is logged in main (grep, 2026-11-16)
#### Scenario: The owner reads the running process
- **WHEN** the owner reads `/actuator/metrics` or `/actuator/info` **THEN** `BoardOnTomcatTest` pins both
#### Scenario: The web surface changes
- **WHEN** a filter or a route is added **THEN** `ThreatModelTest` fails on one `docs/threat-model.md` omits (V15)

### Requirement: The policy hashes the import map the board serves
The `script-src` hashes SHALL be those of the import maps of the folder the board is served from: `orchestrator.board.dir` when set, else the jar's.
#### Scenario: A board folder with its own import map
- **WHEN** `board.dir` names a folder whose import map differs from the jar's
- **THEN** the policy carries the hash of the folder's import map

### Requirement: jagt has no OAuth
`/register` and `/.well-known/oauth-*` SHALL answer 404, not 403, with a body naming the cause.
The body says jagt has no OAuth, a stale root token after a restart leads a client there, and the session restarts.
Each such request SHALL log one structured WARN.
#### Scenario: A root session holds a token from before jagt restarted
- **WHEN** a client refused on `/mcp` with a stale root token posts `/register` or reads `/.well-known/oauth-authorization-server`
- **THEN** it gets 404 naming the stale token and the restart, never 403 "no Origin"

### Requirement: The board stays on loopback or behind a login
`orchestrator.auth` SHALL be `none` (default: loopback, no login), `password` (a bcrypt hash, never logged) or `oidc` (`oidc-login`).
`none` with a `server.address` beyond loopback, `auth.allowedHosts` or a non-loopback `server.publicUrl` refuses the start naming `auth`.
`password` guards the board, `/api` and `/api/events`: a browser is sent to `/login.html`, `/api` answers 401. `/mcp` and `/api/agent/` take no login;
off loopback or forwarded, they answer 401 without the Master token.
#### Scenario: No login
- **WHEN** `auth` is `password` and a browser opens the board without logging in; **THEN** it is sent to the login page and `/api` answers 401
#### Scenario: A session
- **WHEN** `auth` is `password` and a session calls `/mcp` with the worktree header
- **THEN** it is served with no login from loopback, and refused 401 off loopback or forwarded without the Master token
#### Scenario: A second machine
- **WHEN** `auth` is `none` and `server.address` is not loopback, or `server.publicUrl` is `https://jagt.example.com`
- **THEN** the start is refused naming `auth`
#### Scenario: A password that is no hash
- **WHEN** `auth` is `password` and `passwordHash` is no bcrypt hash
- **THEN** the start is refused naming `auth.passwordHash` and the command `htpasswd -nBC 10 "" | cut -d: -f2`, never the value

### Requirement: Identity is a password hash or an issuer
A password SHALL be a BCrypt hash read from an environment name, an issuer's subject allow-listed; no default credential SHALL exist.
#### Scenario: Auth is none off loopback
- **WHEN** `auth` is `none` on a non-loopback bind
- **THEN** `AuthCheckTest` fails the start; `OidcLoginOnTomcatTest` holds the issuer login, `MasterTokenTest` the token comparison
#### Scenario: Logout, back-off and audit
- **WHEN** an owner logs out, a peer guesses, or a login succeeds or fails
- **THEN** `PasswordLoginRefusalOnTomcatTest`, `BackedOffPeersTest` and `PasswordLoginOutcomeTest` hold the board-security scenarios
#### Scenario: A mode that is empty or unknown
- **WHEN** `orchestrator.auth.mode` is empty, or a word other than `password`, `oidc` or `none`
- **THEN** one line refuses the start, naming `orchestrator.auth.mode`, its value or `empty`, and `password, oidc or none`

### Requirement: A foreign request is refused
The refused-request door SHALL refuse a foreign Host or Origin unless the host is the `publicUrl`'s or in `auth.allowedHosts`.
It SHALL refuse a write without Origin but to `/mcp` and `/api/agent/`; the firewall SHALL reject a respelled path.
#### Scenario: Behind an ingress, or a stranger posts
- **WHEN** a request's Host is `server.publicUrl`'s or is in `auth.allowedHosts`
- **THEN** the refused-request door lets it through
- **WHEN** a foreign page, a rebound name, a session's `curl` or a respelled `/api;x/…` posts a verb
- **THEN** refused: 403, or 400 where the firewall rejects the spelling; `ToolGate` stops the `curl` first

### Requirement: A request cut by jagt's own stop is no failure
A board request whose command jagt killed because jagt is stopping SHALL answer 503
and log one INFO line `request cut by stop` with `url`, no stack trace.
Every other failure keeps its level.
#### Scenario: A request cut by jagt's own stop
- **WHEN** the human stops jagt while `/api/tasks` runs a command
- **THEN** the request answers 503 and one INFO `request cut by stop` names its `url`; no ERROR and no trace is logged
