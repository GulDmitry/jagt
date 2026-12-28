## ADDED Requirements

### Requirement: A copy runs no Master
The copy's own `jagt.yml` SHALL set `roles.master.mode` to `off` and `roles.master.mine` to an empty list, so the start check finds every required choice.

#### Scenario: A copy's config names every required choice
- **WHEN** a copy is started
- **THEN** its `jagt.yml` sets `roles.master.mode` to `off` and `roles.master.mine` to an empty list
