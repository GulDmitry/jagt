## MODIFIED Requirements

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
