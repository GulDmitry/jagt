## ADDED Requirements

### Requirement: Agent-work practices carry their proof
A practice of agent work SHALL be kept in `docs/agent-work.md`, vendor-neutral, reached from `README.md` by links.
Its proof SHALL be a figure of jagt's recorded real use or a large vendor's published result, never a synthetic run.

#### Scenario: A cold session looks for the agent setup
- **WHEN** a light-model session on a fresh clone is asked for the most effective agent harness setup
- **THEN** it reads `docs/agent-work.md`, pinned by the `docs-agent-work` docs-eval case
