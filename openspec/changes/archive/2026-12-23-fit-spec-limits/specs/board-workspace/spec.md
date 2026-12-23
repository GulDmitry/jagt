## MODIFIED Requirements

### Requirement: Rows keep their place
Rows SHALL keep their order inside their project group, each project by name; only `order: alias` lets a new task take a retired one's place.
The filter box (`/`) matches alias, ticket number or title, and the token `is:mine` keeps the tasks waiting on the human; `Esc` clears.
#### Scenario: A task turns to the human
- **WHEN** a task's checks fail while another task's agent works
- **THEN** its row stays in its project group at its place and wears its attention mark
#### Scenario: Projects by name
- **WHEN** `jagt.yml` lists `beta` before `alpha`
- **THEN** the task list and the launch boxes show `alpha` first; ticking both still sends `beta,alpha`
#### Scenario: The waiting count filters
- **WHEN** the human presses the header's waiting count
- **THEN** the filter box holds `is:mine` and only the cards waiting on the human show, under their project headings
- **WHEN** the human presses clear filters while `is:mine` and a phase are on
- **THEN** both clear and the list shows every task

### Requirement: A task is one row
Each task SHALL be one row of at most two lines: alias, title, badge and the one verb the server marks `onRow`; then the status with its age
and the checks dot. A row whose poll stopped rings its status.
A flagged task's alias chip SHALL carry the card's filled flag mark.
#### Scenario: A title too long for its row
- **WHEN** a1's title is wider than its row
- **THEN** the row ends it in `…`, and hovering the title shows it whole; a title that fits shows no tip
#### Scenario: A poll stops on a closed task
- **WHEN** a1's poll stops while a2 is open
- **THEN** a1's row rings its status
#### Scenario: A task is flagged
- **WHEN** a task is flagged
- **THEN** its row leads its group
- **AND** its alias chip shows the filled flag mark; a cleared flag leaves the chip bare
#### Scenario: Focus from the list
- **WHEN** the human presses the row verb of a task that is not open
- **THEN** Focus runs on that task and the pane keeps the task it had

### Requirement: One task is open beside the list
The picked row SHALL open in a pane as the task's card, whole, and its status history; the pane stays in view while the list scrolls. With
nothing picked, the first task waiting on the human is open, else the first row. Under 1200 px the pane replaces the list, and `Esc` or its
back button returns.
#### Scenario: Picking a row
- **WHEN** the human picks a2's row
- **THEN** a2's card stands in the pane and its row reads selected
#### Scenario: A link names a task
- **WHEN** a banner opens the board on `?task=a2` and the human clears the filter
- **THEN** every row is back and a2 stays open

### Requirement: The tab says what waits
The page's title SHALL read `(n) jagt` while n tasks wait on the human, and `jagt` otherwise. Its icon SHALL wear a red dot while a task
shows a problem, a job's last run failed or `act` stopped. Else it wears an amber one while a task waits.
#### Scenario: One task waits
- **WHEN** one task's checks fail
- **THEN** the title reads `(1) jagt`

### Requirement: A change while closed is bold
A row whose status moved since the human last had it open SHALL show its title bold until it is opened. What was seen is kept in this
browser alone; a task met for the first time counts as seen.
#### Scenario: A round comes back
- **WHEN** a2's status moves while a1 is open
- **THEN** a2's title is bold, and picking a2 clears it

### Requirement: Keys walk the list
`j` and `k` SHALL move the open task down and up the list. `n` SHALL open the next task waiting on the human. `f` SHALL run Focus on the
open task. `o` and `g` SHALL select its Code and Diff tabs. A key does nothing while the human types into a field or a dialog is open.
A shortcut's label SHALL name the modifier of the human's platform: `⌘K` on Apple, `Ctrl+K` elsewhere.
#### Scenario: The next task waiting
- **WHEN** a1 and a3 wait on the human, a1 is open and the human presses `n`
- **THEN** a3 is open
#### Scenario: A shortcut on Linux
- **WHEN** the board opens in a browser on Linux
- **THEN** the palette's button reads `Ctrl+K`
#### Scenario: Code and Diff by key
- **WHEN** a1 is open and the human presses `o`, then `g`
- **THEN** the Code tab is selected, then the Diff tab, and a1's card shows no Code or Diff button

### Requirement: The header says only what needs a look
The header SHALL hold the count of tasks waiting on the human, a failed job and `act` stopped. It holds the Master while it acts, review
polling while it is off, the filter, one Reports menu and New task. A failed job's chip opens the jobs.
#### Scenario: A job fails
- **WHEN** a job's last run failed
- **THEN** a chip says how many of how many failed, and pressing it opens the jobs with that row marked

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

### Requirement: The history names who asked
Each step of a task's status history SHALL name who asked for it (`task/turn/ActionOrigin`), the opening step what opened the task: the
board, the palette, a task session's MCP call, the root session's or the tracker. A step jagt took unasked names nobody. A step whose asker
gave a reason SHALL show it in the step's hover alone. The history holds 50 steps. Past that the oldest after the opening step drop; the
opening step stays. Time held per owner leaves out the gap after it.
#### Scenario: Opened twice, then the root moves one
- **WHEN** ABC-42 is opened on the board and ABC-43 by an `initialize_task` call
- **THEN** ABC-42's first step reads `board` and ABC-43's `mcp`
- **WHEN** the root session, holding the Master token in no task's worktree, moves ABC-42
- **THEN** that step reads `root`, and ABC-42's session does not take it as its own answer
#### Scenario: Why a step was taken
- **WHEN** ABC-42's session hands back with `why` "work done, tests green, ready for review"
- **THEN** hovering its REVIEW_PENDING step reads that sentence, and neither the card nor the step's row shows it
#### Scenario: A long task
- **WHEN** ABC-42 opened on the board takes a 60th step
- **THEN** its first step still reads `board`, the next 49 are the most recent, and no status is charged the time between
