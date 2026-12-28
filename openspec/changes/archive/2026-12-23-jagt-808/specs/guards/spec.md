## ADDED Requirements
### Requirement: A sandbox reaches the hosts its configuration names
When `sandbox.enabled` is `true`, a session SHALL reach every host unless `sandbox.allowedDomains` lists them, and then only those.
An empty list allows none.
`sandbox.outsideAllowed` and `sandbox.weakNetwork` SHALL default to `true`; `false` closes each.
The agent CLI's driver writes the three into its own sandbox settings (`ClaudeSettingsJson`).
#### Scenario: One domain allowed
- **WHEN** `sandbox.allowedDomains` is `[repo.maven.apache.org]` and the session calls another host
- **THEN** the sandbox refuses the call and the task goes on
#### Scenario: Unset
- **WHEN** `sandbox.allowedDomains` is unset **THEN** the settings allow `*`, with both switches on
#### Scenario: Locked down
- **WHEN** both switches are `false` **THEN** the session cannot ask to run a command outside the sandbox
