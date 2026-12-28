## ADDED Requirements

### Requirement: A fact is a typed observation
A fact the chart reads from outside SHALL be an `Observation`: ids, enums, numbers and booleans, naming its coverage,
what the read saw of what the source holds. Every observation type SHALL have an unread variant with its cause.
Text from a model, a CLI screen, git or the code host SHALL NOT become a fact unparsed
([0291](../../../docs/decisions/0291-every-fact-the-chart-reads-is-a-typed-observation.md), `observations-typed`).

#### Scenario: A read sees part of its source
- **WHEN** a read lists a capped page of what the host holds
- **THEN** its observation is the unread variant naming the cause, and no caller maps it to true, false, empty or a default
- **AND** the next read starts again, never keyed by a fallback

#### Scenario: A fact carries text
- **WHEN** an observed record or an `Observation` has a `String`, `Optional<String>`, `List<String>` or `JsonNode` component
- **THEN** `observations-typed` counts it, and the count only falls

#### Scenario: A model's answer is read
- **WHEN** a class depending on `port/assistant` builds an `Observation`
- **THEN** `observations-typed` counts it: a model's answer is a judgement, never an observation
