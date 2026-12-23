## MODIFIED Requirements
### Requirement: A deploy in flight is finished, re-run once and stopped by one row
The deploy's recorded steps and each read that listed its pipelines SHALL stamp its beat; a read that listed none SHALL NOT.
Past the ceiling at `REVIEWED` or `APPROVED`, the reconcile job SHALL press `deploy` once more from the recorded steps.
A pipeline red on the code SHALL be recorded, then re-run once by the reconcile job; past the ceiling unread it stops `DEPLOY_UNREAD`.
`StepPolicy` SHALL hold each step's deadline, retries, restarts and ending: one row per `ProgressStep`, so a new step fails the build without it.
#### Scenario: A press that stopped part way, and a red pipeline
- **WHEN** ABC-42's `deploy` landed one of two repositories and stayed at `REVIEWED` past the ceiling
- **THEN** the reconcile job presses `deploy` once and the press resumes at the second repository
- **WHEN** the pipeline on ABC-42's deploy commit reads red on the code
- **THEN** it is re-run once, recorded before it is sent, and a second red hands the deploy back
