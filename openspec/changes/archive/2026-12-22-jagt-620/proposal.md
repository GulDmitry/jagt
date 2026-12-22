## Why

A deploy pipeline whose job died in `get_sources` on a code-host outage was read as red on the code, because the host names that
death `script_failure`. The task landed on `DEPLOY_CONFLICT`, a conflict the session cannot resolve.

## What Changes

- The GitLab driver reads the trace of a `script_failure` job and tells it as infrastructure when the job ended before `step_script` ran.
- A job that failed inside `step_script` stays on the code.

## Capabilities

### Modified Capabilities

- `deploy-check`: a driver tells a job dead before its script step as infrastructure.
