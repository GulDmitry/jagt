## ADDED Requirements

### Requirement: A lift re-runs a red deploy
A human's `lift` of a task held at `DEPLOY_CONFLICT` by a red pipeline SHALL run the failed jobs of that deploy commit's pipeline
again. The answer names it.

#### Scenario: A lift on a red deploy
- **WHEN** a human lifts ABC-42, held at `DEPLOY_CONFLICT` by a red pipeline
- **THEN** the failed jobs of the pipeline on its deploy commit run again and the answer names the re-run
