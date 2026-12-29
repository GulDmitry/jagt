## MODIFIED Requirements

### Requirement: A red round goes back to the session
The sweep SHALL relay a red round's failing job lines to its session as `<checks>`, a clue. Read twice they MUST read the same, or every
poll re-briefs. The tick lands `CI_FAILED` ([task-flow](../task-flow/spec.md)). A red the host calls infrastructure is not relayed:
[infra-wait](../infra-wait/spec.md#requirement-infrastructure-failures-are-waited-out).
A round read taken before the head moved MUST relay, mark and move nothing.
#### Scenario: Pipeline goes red
- **WHEN** the pipeline goes red **THEN** `checks failed` on the card, one notification; the session finds and fixes the cause
- **WHEN** checks are red, no comments **THEN** the agent fixes the build and hands back
- **WHEN** the red is not in the code, or nothing here reads it, and the host does not call it infrastructure
- **THEN** the session changes nothing and asks you, naming the job
- **WHEN** ABC-42's pipeline is red only in a trigger bridge's child pipeline, at any depth **THEN** the round names the child's failing jobs and relays them with every open thread
#### Scenario: A red read taken before a push
- **WHEN** a round read ABC-42's checks red, then the session pushed, and the read lands after the push
- **THEN** it is dropped: nothing is relayed, the status stays, the task does not stop, and the next read of the new head decides
