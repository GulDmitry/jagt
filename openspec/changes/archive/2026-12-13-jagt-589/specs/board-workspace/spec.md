## MODIFIED Requirements

### Requirement: Every job can run now
The jobs SHALL show as rows grouped by whom each serves, with the server's words, the last run and its error; the next run sits in the row's
hover. Each row's Run now sends `run <job>`. An open jobs table SHALL repaint when any job's run starts or ends.

#### Scenario: Running a job by hand
- **WHEN** the human presses Run now on jarwatch
- **THEN** it runs within a second, and the toast says so

#### Scenario: A slow job ends
- **WHEN** the human presses Run now on a job that takes a while, and the run ends
- **THEN** its row shows running while it runs, then its new last run with Run enabled, without reopening the jobs

#### Scenario: Run now on a stopped board
- **WHEN** the board is stopped and the human presses Run now
- **THEN** the toast says the board is stopped, and the job does not run
