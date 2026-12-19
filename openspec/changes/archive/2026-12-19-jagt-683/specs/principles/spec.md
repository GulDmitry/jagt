## MODIFIED Requirements

### Requirement: Deterministic beats judged
A trigger, a guard and a legal-move set SHALL be the machine's; only judgement SHALL be a model's.
A rule SHALL be held by a check that fails on drift, never by a reader's memory.
A procedure with one right answer SHALL be a script with exit codes, and a model SHALL act only on its exits.

#### Scenario: A rule can be checked
- **WHEN** a rule can be decided from the tree
- **THEN** a rule test or a fitness function holds it

#### Scenario: A procedure has one right answer
- **WHEN** a procedure has one right answer
- **THEN** it is a script with exit codes, and the model reacts only to the exits

## ADDED Requirements

### Requirement: A model rung follows fixed facts and cost
A model rung SHALL come from fixed facts of the work (kind, size, the check that went red), never a model's reading;
a model routes only what none decides.
Work SHALL start on the cheapest rung and climb on a red check: its own check, then effort, then the next model.
A rung SHALL stay only while its expected cost, fallback included, is below the next rung's on recorded runs.
Context SHALL be cut before model price ([agent-work](../../../docs/agent-work.md#model-routing)).

#### Scenario: A rung is chosen
- **WHEN** work needs a model rung
- **THEN** its kind, size and red check choose the rung, and a model routes only what no such fact decides

#### Scenario: A check goes red
- **WHEN** work on the cheapest rung meets a red check
- **THEN** it climbs: the check the model runs itself, then effort, then the next model

#### Scenario: A rung costs more than the next
- **WHEN** a rung's recorded expected cost, fallback included, exceeds the next rung's
- **THEN** the rung is dropped

#### Scenario: A cheap model re-reads a large context
- **WHEN** a cheap model would re-read a large context
- **THEN** the context is cut before a model is priced
