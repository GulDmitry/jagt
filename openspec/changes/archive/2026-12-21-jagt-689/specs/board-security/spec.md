## ADDED Requirements

### Requirement: Identity is a password hash or an issuer
A password SHALL be a BCrypt hash read from an environment name, an issuer's subject allow-listed; no default credential SHALL exist.
#### Scenario: Auth is none off loopback
- **WHEN** `auth` is `none` on a non-loopback bind
- **THEN** `AuthCheckTest` fails the start; `OidcLoginOnTomcatTest` holds the issuer login, `MasterTokenTest` the token comparison
#### Scenario: Logout, back-off and audit
- **WHEN** an owner logs out, a peer guesses, or a login succeeds or fails
- **THEN** `PasswordLoginRefusalOnTomcatTest`, `BackedOffPeersTest` and `PasswordLoginOutcomeTest` hold the board-security scenarios

### Requirement: Headers, cookies and transport are set for a hostile network
The board's CSP SHALL name its origin; the server starter SHALL set a secure cookie, session timeout and forwarded headers, the Ingress a tls block.
#### Scenario: A response leaves the board
- **WHEN** any response leaves the board **THEN** `BoardAssetsTest` and `BoardVendorLoadTest` hold the policy and the vendored files
#### Scenario: A server is started behind TLS
- **WHEN** the server starter or the Ingress is read **THEN** `ServerStarterTest` and `KubernetesManifestsTest` hold the cookie, timeout and tls block

### Requirement: Management is exposed as little as possible
Only the health probes SHALL be public, metrics and build info SHALL answer the owner, a secret SHALL be named by its environment key.
#### Scenario: A secret reaches a log
- **WHEN** a log line would carry a password, a secret or a token
- **THEN** `LogbackTargetTest` and `failure-cause-from-message` hold the log shape; no secret key is logged in main (grep, 2026-11-16)
#### Scenario: The owner reads the running process
- **WHEN** the owner reads `/actuator/metrics` or `/actuator/info` **THEN** `BoardOnTomcatTest` pins both
#### Scenario: The web surface changes
- **WHEN** a filter or a route is added **THEN** `ThreatModelTest` fails on one `docs/threat-model.md` omits (V15)
