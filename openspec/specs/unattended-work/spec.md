# unattended-work Specification

## Purpose
Holds what jagt does unasked, its polls and jobs; read it before adding a job or changing a cadence.

## Requirements
### Requirement: The auto-review poll only reads and drafts
The poll (`AutoReviewScheduler` → `ReviewSweepService`) SHALL only read and draft: threads relayed, the agent fixing locally into
`review_replies.md`, the diff and drafts left for `code <alias>`. A reply reaches the host only by a ship: the human's, or the Master's
in `act` where `roles.master.mine` keeps no `reply`, as in the server starter (P3 and S1 of [review-actors](../review-actors/spec.md)).
Rounds: [review](../review/spec.md).
#### Scenario: Sweep by hand
- **WHEN** you type `review <task>`
- **THEN** it runs the sweep
- **AND** a round that answered every comment and changed no code is not your move: the open threads are the reviewer's
### Requirement: Detection is deterministic and a host write is named
Detection SHALL be deterministic (a cadence, a status, an open request), a new trigger's too.
A host write is a re-run after an infrastructure death ([infra-wait](../infra-wait/spec.md)), a note ([code-review](../code-review/spec.md))
or a label the project named ([git](../git/spec.md)). A project that [ships by jagt](../git/spec.md#requirement-jagt-ships-where-a-project-says-so)
adds its push and request, off by default.
#### Scenario: A new trigger
- **WHEN** a trigger is added to the poll
- **THEN** it detects by a cadence, a status or an open request, never by a model's word
### Requirement: An open request is what the poller watches
`AutoReviewCadence.polls` SHALL watch an open request, never a status: an unmerged one exists and the task is not DONE. At `REVIEWED`, `APPROVED` or
`DEPLOYED` only a reviewer moves it on: it is read every `maxIntervalMinutes`, and past its window up to `waitingMaxIntervalMinutes` (60).
#### Scenario: Comments after hand-back
- **WHEN** comments arrive after the agent handed back
- **THEN** the next poll picks them up
- **AND** threads the reviewer never resolves keep polls going; the agent is re-briefed only when the round changed
#### Scenario: Deployed, green, unapproved
- **WHEN** a deployed task comes back green and unapproved
- **THEN** it stays `deployed`, read every `maxIntervalMinutes` from the start: a poll never moves work that went out
### Requirement: The polling window is per round
The window SHALL run per round from `mrCreatedAt`, restamped on each entry into CI_POLLING, kept by a repeat, else `requestOpenedAt`.
#### Scenario: A wait on the reviewers outlives the window
- **WHEN** ABC-42 is `REVIEWED`, `waitingMaxIntervalMinutes` is 240 and 36h have passed since its round began
- **THEN** it is still watched and read every 150 minutes, owned by CI with no attention asked, until approved, merged or closed
#### Scenario: Polling stopped
- **WHEN** a round not waiting on reviewers outlives `autoReview.windowHours`
- **THEN** the card says `polling stopped` and asks for you, and one banner says so, none again after a restart
### Requirement: The cadence is the whole policy
`AutoReviewCadence` SHALL be the whole policy: enabled, the interval ramp, `watch(task, now)` → `task/review/AutoReviewWatch` (the
next-poll stamp, window elapsed, off, or nothing). `AutoReviewScheduler.decide` SHALL translate the same watch.
#### Scenario: An open request nothing polls
- **WHEN** a request is open and nothing polls it
- **THEN** the card says `polling off` or `cannot time this`: `sweep` by hand
- **AND** a round a poll cannot read is retried, then one desktop ping names what stopped it
- **AND** its request is read again only when its fingerprint or notes change, or you `sweep`
### Requirement: Polling is the install's property
Whether polling runs SHALL be said once above the grid (`Board.autoReview` → `cadence.summary()`), never per card. A card's countdown SHALL be an
absolute stamp (`core/format.js`).
#### Scenario: Is anything polling
- **WHEN** you ask whether anything is polling **THEN** the header says `auto-review on` or `off`
### Requirement: Unattended work is a declared kind
Each unattended job SHALL be a `job/Job`: id, one line for the human, an interval or `null` for once at startup, `run()` returning its outcome.
`job/Jobs` schedules each on the shared `TaskScheduler` once ready: never overlapping itself, the next run stamped from the start of the last,
a throw booked against that job. A job failing with one cause run after run logs ERROR once, DEBUG after, and ERROR with `repeats` at most hourly.
#### Scenario: Anything else running
- **WHEN** you ask what else runs behind your back **THEN** the header shows the next unattended job and one that failed; `jobs` has the detail
#### Scenario: A job names itself nothing, or outlasts its interval
- **WHEN** a job declares a blank id **THEN** jagt refuses to start, naming the job's class
- **AND** a run lasting longer than the job's interval is followed the moment it ends, never beside it
#### Scenario: A job fails every minute
- **WHEN** a job fails alike every tick for an hour **THEN** the log holds the first ERROR and a repeat ERROR with the runs since
#### Scenario: A job handles a failure itself
- **WHEN** a job returns `Faulted` for a failure it read, a helper returned or a write met, or isolates an item's through `isolated` or `carry`
- **THEN** the head's jobs chip and `jobs` name that job with its first cause until a run returns `Ran`; the runner logs it WARN once, DEBUG on repeat
- **WHEN** a job returns `Skipped` or `Ran` **THEN** the runner logs DEBUG `job skipped` or `job ran`, and the job shows clean
- **WHEN** a run returns no outcome **THEN** the runner counts it `Faulted`, cause `the run returned no outcome`
- **WHEN** a task job faults, or a Master write answers `Unwritten` or `Gone` **THEN** its run answers the first fault, else the first `Gone`
#### Scenario: A task moved on while a job read it
- **WHEN** a job meets a task or its worktree removed or moved on since it read it, and returns `Gone` or throws `TaskMovedOn`
- **THEN** the run ends with one INFO line `job dropped`, no ERROR, no failure; the next run reads the task as it is
#### Scenario: A job cannot write its own file
- **WHEN** a job's stamp file cannot be written
- **THEN** the run fails with that cause, once ERROR by the runner, and the job shows failed until a run writes it
### Requirement: A restart keeps the run before
`logback-spring.xml` SHALL drop Boot's rolling appender; `surface/ui/log/LogFileRoll` SHALL roll the file into `.1` before it opens
and keep the `.1` it replaces as a dated archive for 14 days.
#### Scenario: Restart
- **WHEN** jagt starts **THEN** the log holds this run, its `.1` the run before, and the runs before that sit beside it dated
### Requirement: A second wording of a rule merges into it
When a written rule leaves `memory/routing.md` at its ceiling, one read of the whole file SHALL name two rules placing the same items
(`RoutingAssistant.sameRules`). jagt SHALL merge them only where both place in one project, adding their counts and dating the dropped wording
(`RoutingMemory.merge`).
#### Scenario: Two wordings place in one project
- **WHEN** the read names two rules placing in one project
- **THEN** the dropped one's count joins the kept one's, and it stays as a dated line
- **AND** two rules placing in different projects both stand
### Requirement: Two jobs keep the machine tidy
Each of these jobs SHALL do its one thing unasked:
- `jarwatch`: each minute, tells you the jar this process runs from was rebuilt underneath it.
- `orphanscan`: at startup, deletes jagt's own worktree residue and warns about leftovers holding work or secrets.
`run <job>` SHALL make one job due at once instead of at its interval.
#### Scenario: A husk of a worktree, work that landed
- **WHEN** a worktree directory jagt cut has lost its checkout and holds no copied secret, whatever a build or a tool wrote there since
- **THEN** `orphanscan` deletes it at startup
- **WHEN** you run `run orphanscan`
- **THEN** it runs at once; a job already running, or one nobody declared, is refused
### Requirement: Three jobs read the tracker
Each job SHALL do its one thing unasked: `ticket-prefetch` reads each working task's ticket once per IN_PROGRESS stint, kept beside `state.json`
and booked as `TICKET_TEXT`; `intake`, with `tracker.mode` `take` or `both`, starts a task on every item ready for one, none while
`tracker.intake.maxYours` open tasks are the human's move; `ticket-close`, with `close` or `both`, closes a task whose item reached `doneStatus`.
#### Scenario: Intake waits on the human's reviews
- **WHEN** `tracker.intake.maxYours` is 3 and three open tasks are the human's move
- **THEN** the next poll starts no item and you are told once that intake waits on your reviews
- **WHEN** one of those three tasks leaves the human's move
- **THEN** the next poll starts ready items again, and the pause notice is not repeated
- **WHEN** `tracker.intake.maxYours` is unset **THEN** intake starts every ready item up to `maxTasks`
#### Scenario: What the tracker jobs do
- **WHEN** nothing routes ABC-42, and a later label names its project
- **THEN** each poll tries ABC-42 again; you are told once, a restart included, that intake cannot start it; the poll after the label starts it
- **WHEN** an item reaches `doneStatus` under `tracker.mode: close`
- **THEN** `ticket-close` closes its task
- **WHEN** a name is read under `tracker.workflow` `jira` or `none`
- **THEN** `jira` takes `ABC-42`, `none` takes no name, and no read of an item is made for the rest
- **WHEN** `tracker.workflow` is `none` and a request is resumed on branch `ABC-42`
- **THEN** no tracker is asked about it
- **WHEN** a new stint begins for a task whose ticket was read
- **THEN** it is read again; its text replaces the kept one, none where the tracker's change fingerprint is unchanged
- **WHEN** a restart begins inside a stint **THEN** it reads none; a failed read waits for the next stint
### Requirement: A task has a ceiling of unattended moves an hour
jagt SHALL count, per task, the moves of the last hour since its last `lift` whose `ActionOrigin` is `unattended()`; a board press,
palette command, root session or report is none. At `loopBreaker.perHour` (default 20) the next Master press, conflict deploy, auto-review
poll or round SHALL NOT be made. The task SHALL stop as `PACE`, its status kept. A human press SHALL never be refused.
#### Scenario: Too many moves in an hour
- **WHEN** ABC-42 made 20 unattended moves in the last hour
- **THEN** the next is not made and the card asks `lift the stop`
- **AND** with some of the 20 over an hour old, or before the last lift, the next is made
### Requirement: A Markdown file may be the tracker
With `tracker.workflow: file`, jagt SHALL read the items of the Markdown file `tracker.file` itself, without a model.
A top-level `- [ ] **ABC-42 — Title**` line is an item, `[ ]` reading as `open` and `[x]` as `done`; its body runs to the
next top-level list line or heading. A key the file holds, or its link `file://<tracker.file>#<key>`, is answered from it;
any other reference is read as before. Startup refuses `file` without `tracker.file`.
#### Scenario: An unchecked item
- **WHEN** the file holds `- [ ] **ABC-42 — A title**` and `startStatus` is `open` **THEN** intake takes ABC-42
#### Scenario: A checked item
- **WHEN** ABC-42 is checked `[x]` and `doneStatus` is `done` **THEN** its task closes
#### Scenario: An item's own link
- **WHEN** a read names `file://<tracker.file>#ABC-42` **THEN** the file answers it at no cost, and no model is asked
#### Scenario: An unreadable file
- **WHEN** the file is missing or unreadable
- **THEN** the poll is skipped with a warning naming the cause, and no item is taken as gone
#### Scenario: A reference the file does not hold
- **WHEN** you run `do <url>` or name a key the file lacks
- **THEN** it is read through your MCP servers as without the file tracker
### Requirement: The activity report is the task activity log
`command/activity/ActivityReport` SHALL list every status change of every live and every finished task, newest first: time (UTC), task, from and to
status, origin. A kind and a project key after the verb filter it. A report line naming a task still on the board SHALL open that task.
#### Scenario: Live and finished tasks merge
- **WHEN** finished ABC-1 changed at 03:00 and live ABC-2 at 02:00
- **THEN** ABC-1's line stands above ABC-2's
- **AND** a finished task ends in `done`, stamped at its retirement, and at most the newest 200 lines show
#### Scenario: A filter
- **WHEN** the human types `activity alpha stopped`
- **THEN** only changes of `alpha` tasks into `CI_FAILED` or `DEPLOY_CONFLICT` are listed
- **AND** `created` is a task's first step, `shipped` is `SHIPPING`, `deployed` is `DEPLOYED`, `done` is `DONE`
- **AND** `activity shipped done` answers the usage line, and a filter matching nothing says which it was
#### Scenario: A line opens its task
- **WHEN** the human presses `ABC-2` in a line while ABC-2 is on the board
- **THEN** the report closes and ABC-2 opens
- **AND** a finished task's line stays text
### Requirement: A review read is bounded
The host's driver (`CodeHost.openThreads`) SHALL read a request's unresolved threads, never the model.
It SHALL list the 20 oldest with link and every note, and their total. It SHALL read every discussion page.
The round brief SHALL say how many threads were left out; a later round brings them once these are answered.
#### Scenario: More threads than the cap
- **WHEN** a request holds 173 unanswered threads **THEN** the round lists 20 with text, says 173, names 153 left out
### Requirement: A review sweep is one narrow model call
The review sweep SHALL ask the model for the request, its approval, its pipelines, merged and closed, and no thread.
A sweep read that came back with nothing SHALL NOT be asked again.
#### Scenario: A read that came back empty
- **WHEN** the model's sweep of a request ends with no answer **THEN** one model call was paid, and no second
### Requirement: A custom job is four keys in jagt.yml
`jagt.yml` MAY list custom jobs under `jobs.custom`, each with four keys and no logic:
- `id`: unique among the custom jobs.
- `cron`: a Spring cron expression, read in UTC.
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
