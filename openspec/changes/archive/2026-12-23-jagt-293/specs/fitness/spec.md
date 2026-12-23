## MODIFIED Requirements

### Requirement: fitness.yml is validated before any fitness function runs
Loading `fitness.yml` SHALL fail before any fitness function runs, with a `FitnessConfigException` naming the key.
The causes are an unknown key, a wrong type, a missing threshold, an unknown fitness function id and an unknown selector.
So is what an engine cannot measure: a missing selector, a `measure` its `per` does not size, a `set` naming no source set,
a `regex` that does not compile. Each cause has its own test.
#### Scenario: An unknown key, id or selector, a wrong type or a missing threshold
- **WHEN** a fitness function holds a key outside the fitness function keys
- **THEN** loading fails with a `FitnessConfigException` naming that key and no fitness function runs
- **WHEN** a threshold holds text, a function holds neither `max` nor `min`, or a `max 0` archunit row has `except` but no `exception`
- **THEN** loading fails with a `FitnessConfigException` naming the key or the fitness function
- **WHEN** a fitness function names a `fitness` id no `Fitness` class carries, or a selector outside its engine's grammar
- **THEN** loading fails with a `FitnessConfigException` naming the id or the selector
#### Scenario: A scan function lacking what it measures with
- **WHEN** a scan function is `per: line` without `regex`, holds neither `glob` nor `set`, or sizes with a `per` and `measure` that do not pair
- **THEN** loading fails with a `FitnessConfigException` naming the missing or unsupported selector
- **WHEN** a scan function holds `regex: "("`
- **THEN** loading fails with a `FitnessConfigException` naming the `regex` key

### Requirement: An exception to a named bad practice names a decision holding two agreements
A fitness function MAY carry `exception: "<number>"`, the decision granting the exceptions of its `except` list; a `max 0` archunit row naming a
class in `except` SHALL. That decision's Status SHALL hold a line `Owner approved <date>` and a line `Reviewer agreed <date>, <who>`; so SHALL every
decision whose Status opens a line with `Exception`. An `exception` naming no decision fails the same check. A named bad practice SHALL be a `max 0`
function or a counted ratchet that only falls.
#### Scenario: A decision lacking one agreement
- **WHEN** an exception decision's Status lacks the owner's approval or the reviewer's agreement
- **THEN** `DecisionIndexTest` fails naming the decision
#### Scenario: A first new use of a named practice
- **WHEN** a change adds a `Thread.sleep` to main beyond the ratchet's number
- **THEN** the fitness run fails naming `sleep-in-main`
