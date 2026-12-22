## Why

Three jobs each decided a deploy retry or stop: one pressed on approval, one counted unread reads to a stop, one re-ran a red
pipeline; a press that stopped part way was retried by none. Decision 0260 gives them one row.

## What Changes

- The deploy's recorded steps and its listed reads stamp the deploy beat; a read that listed no pipeline does not.
- Past its ceiling at `REVIEWED` or `APPROVED`, a recorded press is finished from its steps once.
- A red the code owns is recorded, then re-run once by the reconcile job; silence past the ceiling stops `DEPLOY_UNREAD`.
- `DeployOnApprovalJob` is deleted; the reconcile job's deploy effect presses on `APPROVED`.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: the deploy row.
- `deploy-on-approval`: the reconcile job presses, not a job of its own.
