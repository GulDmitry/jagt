## ADDED Requirements

### Requirement: A lease names the tip jagt pushed
Where `projects.<p>.ship.by` is `jagt`, a push of the task's branch refused as non-fast-forward SHALL repeat under `--force-with-lease=<ref>:<sha>`, `<sha>` the tip jagt pushed last.
Any other refusal, and a refusal where jagt pushed nothing before, SHALL fail the report with the cause.
#### Scenario: A lease names the tip jagt pushed
- **WHEN** the session rebased ABC-42 and the push is refused as non-fast-forward **THEN** it repeats under a lease on the tip jagt pushed last
- **WHEN** the host refuses for a hook, a protected branch or a commit jagt never pushed **THEN** nothing is overwritten and the report is refused with the cause
