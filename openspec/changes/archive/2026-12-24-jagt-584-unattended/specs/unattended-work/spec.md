## ADDED Requirements

### Requirement: A custom job is four keys in jagt.yml
`jagt.yml` MAY list custom jobs under `jobs.custom`, each with four keys and no logic:
- `id`: unique among the custom jobs.
- `cron`: a Spring `CronExpression`, read in UTC.
- `prompt`: a file beside `jagt.yml`.
- `tools`: the MCP tools the call may use; the human's list, not checked for read-only (`ConfigCheck`).
Each tick SHALL make one headless call (`RoutingAssistant.ownJob`) answering `{summary, notify}`; the row shows the last summary.
#### Scenario: A custom job entry is wrong
- **WHEN** an entry has a blank or repeated `id`, a `cron` Spring cannot parse, or a `prompt` that is not a file
- **THEN** jagt refuses to start, naming the key and its value
#### Scenario: A custom job entry is right
- **WHEN** every entry holds an `id`, a valid `cron` and an existing `prompt` file
- **THEN** jagt starts and reports no problem
#### Scenario: A tick runs the job
- **WHEN** the `cron` of a custom job fires
- **THEN** one call runs, metered and under the spend ceiling and the breaker, with the text of its `prompt` file
- **AND** only its listed `tools` are allowed, a bare server as its reads, and its summary shows in the job's row
#### Scenario: The answer says notify
- **WHEN** a run's answer holds `notify` true **THEN** its summary is told as the `custom-job` point, through the channels routed for it
- **WHEN** `notify` is false **THEN** the summary only shows in the job's row
#### Scenario: The answer does not fit
- **WHEN** the answer is not `{summary, notify}`, holds no summary, or names a failure
- **THEN** the run fails with that cause and the head's jobs chip names the job
#### Scenario: A tick while the last run goes
- **WHEN** a tick falls while the last run of that job still goes
- **THEN** it is skipped: no second run starts beside the first
