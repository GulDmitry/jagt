## ADDED Requirements

### Requirement: A fact is found, never asked
A session SHALL search every source it reaches before a question: its repositories, any registered project on its base branch, the MCP tools
it holds (error tracker, logs, tracker), read-only databases and precedent in the code. Its question SHALL ask only a decision nobody gave, or
a fact no reachable source holds, and name the sources searched. Its plan step SHALL find what the ticket leaves open and ask only the decision left.

#### Scenario: A fact the error tracker holds
- **WHEN** ABC-42 leaves open a fact its error tracker holds
- **THEN** the session searches it before any question and asks nothing about that fact

#### Scenario: A fact another project holds
- **WHEN** ABC-42 leaves open a value another registered project computes
- **THEN** the session reads that project's base branch and asks the human nothing about it

### Requirement: A fact question naming no source is returned
The Master SHALL answer a question that asks a fact and names no source searched with "find it". It SHALL list the sources the brief names.

#### Scenario: A fact asked unsearched
- **WHEN** ABC-42's session asks which customer an order belongs to and names no source it searched
- **THEN** the Master answers "find it" with the sources, and the human is not paged
