## REMOVED Requirements

### Requirement: The code reviewer reads a task's diff before its ship
**Reason**: What the code reviewer reads and relays is the code reviewer's, stated once.
**Migration**: See code-review "The code reviewer reads a task's diff before its ship".

### Requirement: Review bots are answered, bounded per thread
**Reason**: What the code reviewer answers is the code reviewer's, stated once.
**Migration**: See code-review "Review bots are answered, bounded per thread".

## RENAMED Requirements
- FROM: `### Requirement: GitHub approval without a required review`
- TO: `### Requirement: A GitHub approval counts where no review is required`

## MODIFIED Requirements

### Requirement: Pipeline status is one of jagt's five words
`TaskState.pipelineStatus` SHALL hold a driver's word for the pipeline
([deploy-check](../deploy-check/spec.md#requirement-a-driver-tells-its-hosts-words-in-jagts-five)); `flow/deploy/Pipeline` parses it.
A round reading no listing SHALL write nothing, the last word standing flagged. The third such round running since the `lift`
SHALL stop the task, its evidence the reads' words for why; a listing counts anew.
#### Scenario: No checks dot while the host shows a failed run
- **WHEN** no checks dot shows while the host shows a failed run
- **THEN** nobody read one yet; `none` means the host listed none
- **WHEN** a third poll running cannot list ABC-42's pipelines, `list_pipelines: 403 Forbidden`
- **THEN** jagt stops it, and the hover says `3 reads running could not list the checks: list_pipelines: 403 Forbidden`

### Requirement: A red round goes back to the session
The sweep SHALL relay a red round's failing job lines to its session as `<checks>`, a clue. Read twice they MUST read the same, or every
poll re-briefs. The tick lands `CI_FAILED` ([task-flow](../task-flow/spec.md)). A red the host calls infrastructure is not relayed:
[infra-wait](../infra-wait/spec.md#requirement-infrastructure-failures-are-waited-out).
A round read taken before the head moved MUST relay, mark and move nothing.
#### Scenario: Pipeline goes red
- **WHEN** the pipeline goes red
- **THEN** `checks failed` on the card, one notification; the session finds and fixes the cause
- **WHEN** checks are red, no comments
- **THEN** the agent fixes the build and hands back
- **WHEN** the red is not in the code, or nothing here reads it, and the host does not call it infrastructure
- **THEN** the session changes nothing and asks you, naming the job
#### Scenario: A red read taken before a push
- **WHEN** a round read ABC-42's checks red, then the session pushed, and the read lands after the push
- **THEN** it is dropped: nothing is relayed, the status stays, the task does not stop, and the next read of the new head decides
