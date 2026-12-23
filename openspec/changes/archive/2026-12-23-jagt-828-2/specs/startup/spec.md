## MODIFIED Requirements
### Requirement: Configuration lives in jagt.yml
Every setting SHALL live in `jagt.yml` at the repository root, copied from `jagt.desktop.yml.dist`, a starter of live keys with no
description. Every key is described in `docs/configuration/`, and nowhere else. `jagt.server.yml.dist` is a short server starter too.
`ORCHESTRATOR_CONFIG_FILE` SHALL name another file to read instead, one per environment, with no profile involved.
A role's own options SHALL live in its folder, `roles/<id>/role.yml` over its `role.yml.dist`, which describes them.
#### Scenario: Where a setting goes
- **WHEN** you ask where a setting goes
- **THEN** `jagt.yml` at the repository root, copied from `jagt.desktop.yml.dist`; a role's environments, model and runner go in its folder
#### Scenario: Legacy config.json
- **WHEN** jagt refuses to start over `config.json`
- **THEN** it is no longer read, and the refusal prints the `jagt.yml` to write instead
#### Scenario: The server starter
- **WHEN** `jagt.server.yml.dist` is copied to `jagt.yml`
- **THEN** it sets `onStop: end` and `logging: console`, and each key's description is in `docs/configuration/` alone
#### Scenario: One file per environment
- **WHEN** a team keeps `jagt.stage.yml` and `jagt.prod.yml` and sets `ORCHESTRATOR_CONFIG_FILE` to one
- **THEN** jagt reads that file alone
