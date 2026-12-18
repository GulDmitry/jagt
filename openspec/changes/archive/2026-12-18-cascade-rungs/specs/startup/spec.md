## ADDED Requirements

### Requirement: A rung is checked at start
A start SHALL refuse a rung of `agent.tiers` whose `cli`, `model` or `effort` its driver does not accept, naming
`orchestrator.agent.tiers[<n>].<key>`, its value and the accepted values.
It SHALL refuse a `jagt.yml` still setting `agent.model`, naming `agent.tiers`.
#### Scenario: A rung its driver does not accept
- **WHEN** rung two of `agent.tiers` holds `model: gpt` for the `claude` driver, and you start jagt
- **THEN** startup is refused, naming `orchestrator.agent.tiers[1].model`, `gpt` and the models `claude` accepts
#### Scenario: The retired model key
- **WHEN** `jagt.yml` still sets `agent.model`
- **THEN** startup is refused, naming `orchestrator.agent.model` and `orchestrator.agent.tiers`
