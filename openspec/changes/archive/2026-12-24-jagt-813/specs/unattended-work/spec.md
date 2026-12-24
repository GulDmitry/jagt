## MODIFIED Requirements
### Requirement: Detection is deterministic and a host write is named
Detection SHALL be deterministic (a cadence, a status, an open request), a new trigger's too.
A host write is a re-run after an infrastructure death ([infra-wait](../infra-wait/spec.md)), a note ([code-review](../code-review/spec.md))
or a label the project named ([git](../git/spec.md)).
#### Scenario: A new trigger
- **WHEN** a trigger is added to the poll
- **THEN** it detects by a cadence, a status or an open request, never by a model's word
