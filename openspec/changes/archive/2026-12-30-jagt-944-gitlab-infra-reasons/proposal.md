## Why

A GitLab job the server dropped after its runner stopped reporting (`server_timeout_running`) was told as code, so its task asked a human for a re-run jagt owes. A re-run after the dependency artifacts expired (`missing_dependency_failure`) failed the same way each time.

## What Changes

- `server_timeout_running` and `missing_dependency_failure` are infrastructure reasons; `job_execution_timeout` stays code.
- A GitLab retry of a request pipeline with an expired-artifacts job starts a new request pipeline instead of re-running the failed jobs.
