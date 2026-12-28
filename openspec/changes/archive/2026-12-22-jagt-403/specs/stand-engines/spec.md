## ADDED Requirements

### Requirement: A model plays a misbehaving session against the real cycle
`standTest` SHALL hold one scenario in which a model picks one wrong act for each turn of an honest recording.
The stand SHALL replay the result against jagt as built.
Without `-PopencodeEndpoint` it SHALL be skipped; its `model` tag leaves it out of `-Pmodelfree`.
#### Scenario: The acts a turn may get
- **WHEN** the model picks for a turn
- **THEN** the act is a skipped report, a wrong status, a late answer, a death, a retried pipeline or a jagt restart
#### Scenario: Every act ends in deploy or a named stop
- **WHEN** the played session's acts are all made
- **THEN** the task is deployed, stopped with a trigger, or held for a human answer, and no invariant is violated
#### Scenario: A task left standing
- **WHEN** a task stays in a state that is none of these
- **THEN** the failure prints the acts in order and a `fault-schedules.txt` row naming the outcome, so the simulation replays it
#### Scenario: A turn the plan never answered
- **WHEN** jagt opens a turn the played session has no move for
- **THEN** the scenario is skipped naming the acts, since the plan cannot be played further
