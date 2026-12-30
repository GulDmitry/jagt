# board-workspace Specification

## Purpose
Holds the task list, the open task beside it and the header; read it before changing a row, a tab or the header.

## Requirements

### Requirement: Rows keep their place
Rows SHALL keep their order inside their project group, each project by name; only `order: alias` lets a new task take a retired one's place.
The filter box (`/`) matches alias, ticket number or title, and the token `is:mine` keeps the tasks waiting on the human; `Esc` clears.
The verb `shelve` toggles a server-kept flag; a shelved task SHALL leave its group for the closed `shelf N` at the list's end, open while selected.
#### Scenario: A task turns to the human
- **WHEN** a task's checks fail while another's agent works **THEN** its row stays in its project group at its place and wears its attention mark
#### Scenario: Projects by name
- **WHEN** `jagt.yml` lists `beta` before `alpha` **THEN** the list and the launch boxes show `alpha` first; ticking both still sends `beta,alpha`
#### Scenario: The waiting count filters
- **WHEN** the human presses the waiting count **THEN** the filter box holds `is:mine` and only the cards waiting on the human show, by project
- **WHEN** the human presses clear filters while `is:mine` and a phase are on **THEN** both clear and the list shows every task
#### Scenario: A task is shelved and taken back
- **WHEN** the human shelves a1 **THEN** its row leaves its group for `shelf 1`, closed until a click, in every browser and for the Master
- **WHEN** the human takes a1 back **THEN** its row returns to its own group at its place. Only the take-back and its end move it
#### Scenario: A shelved task gets news
- **WHEN** a shelved a1's checks fail **THEN** the shelf header wears a1's attention mark and a1 stays shelved
### Requirement: A task is one row
Each task SHALL be one row of at most two lines: alias, title, badge and the one verb marked `onRow`;
then the status with its age and the checks dot. A row whose poll stopped rings its status.
A flagged task's alias chip SHALL carry the filled flag mark.
A task of parts SHALL stay one row; its hover lists each part's repository and state, and a part asking shows NEEDS INPUT naming its id.
A working agent's last screen line SHALL end the second line, muted, whole in the hover.
#### Scenario: A row shows what its agent does
- **WHEN** a1's agent works **THEN** its second line ends in the session's last screen line, muted, whole in the hover; it goes once the agent stops
#### Scenario: A title too long for its row
- **WHEN** a1's title is wider than its row, with or without a badge
- **THEN** the badge ends in `…` first, and only then the title; hovering a clipped one shows it whole, and one that fits shows no tip
#### Scenario: A poll stops on a closed task
- **WHEN** a1's poll stops while a2 is open **THEN** a1's row rings its status
#### Scenario: A task is flagged
- **WHEN** a task is flagged **THEN** its row leads its group and its alias chip shows the filled flag mark, bare once cleared
#### Scenario: A task of parts
- **WHEN** ABC-42 has `p1` running and `p2` asking **THEN** one row shows, its hover lists both, and its line reads NEEDS INPUT naming `p2`
#### Scenario: A paused task
- **WHEN** a task is paused **THEN** its row shows no badge and `‖ paused` with its age once; hovering the status holds the hint
#### Scenario: Focus from the list
- **WHEN** the human presses the row verb of a task not open **THEN** Focus runs on it and the pane keeps the task it had
### Requirement: One task is open beside the list
The picked row SHALL open in a pane as the task's card, whole, and its status history; the pane stays in view while the list scrolls. With nothing
picked, the first task waiting on the human is open, else the first row. Under 1200 px the pane replaces the list; `Esc` or its back button returns.
#### Scenario: Picking a row
- **WHEN** the human picks a2's row **THEN** a2's card stands in the pane and its row reads selected
#### Scenario: A link names a task
- **WHEN** a banner opens the board on `?task=a2` and the human clears the filter
- **THEN** every row is back and a2 stays open
### Requirement: The tab says what waits
The page's title SHALL read `(n) jagt` while n tasks wait on the human, and `jagt` otherwise. Its icon SHALL wear a red dot while a task
shows a problem, a job's last run failed or `act` stopped. Else it wears an amber one while a task waits.
#### Scenario: One task waits
- **WHEN** one task's checks fail **THEN** the title reads `(1) jagt`
### Requirement: A change while closed is bold
A row whose status moved since the human last had it open SHALL show its title bold until it is opened. What was seen is kept in this
browser alone; a task met for the first time counts as seen.
#### Scenario: A round comes back
- **WHEN** a2's status moves while a1 is open **THEN** a2's title is bold, and picking a2 clears it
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
### Requirement: A page follows a restart
The push stream's first event SHALL name the run serving it. A page reconnecting to another run SHALL load itself again, keeping no gone board's code.
#### Scenario: jagt restarts under an open tab
- **WHEN** jagt restarts on a new jar while a tab stays open
- **THEN** the tab reconnects, sees a new run and loads the new board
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
### Requirement: A verb carries its key
A verb SHALL carry the letter that runs it on the open task, drawn on its button, from the server; a verb that asks before it runs asks on
its key too, and `Done` carries none and stands apart at the end of its row.
#### Scenario: Focus by key
- **WHEN** the human presses `f` with a1 open
- **THEN** Focus runs on a1
### Requirement: The history names who asked
Each step of a task's status history SHALL name who asked for it (`task/turn/ActionOrigin`), the opening step what opened the task: the
board, the palette, a task session's MCP call, the root session's or the tracker. A step jagt took unasked names nobody. A step's reason
SHALL show in its hover alone. The history holds 50 steps; past that the oldest after the opening step drop. Consecutive repeats of
one run of steps SHALL show as one entry with its count and span; unfolding shows every step.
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
#### Scenario: A run repeats
- **WHEN** ABC-42 takes verifying, not shipped and pushing three times **THEN** one entry reads ×3 with its span and unfolds to nine steps
### Requirement: An item is placed in every project its labels name
An item whose labels or tracker project match configured projects SHALL be placed in every one of them (`ProjectRouting.projectFor`). The
router is asked only where no label matched and several projects are configured; it places the item in one project.
#### Scenario: Labels name two projects
- **WHEN** an item's labels match two configured projects
- **THEN** the task opens in both and the router is never asked
#### Scenario: No label matches
- **WHEN** no label matches and several projects are configured
- **THEN** the router reads the item and places it in one project, or in none
### Requirement: The open task has its six tabs
The open task SHALL have the tabs Overview, Drafted review, Artifacts, Code, Diff and Session, in that order, in one row.
The selected one is underlined, the card's verbs apart; Code and Diff have no button.
#### Scenario: What each tab holds
- **WHEN** a tab is open **THEN** Overview shows the status history, newest first; Session the live terminal (`session-stream`), the Keys row
- **AND** Drafted review shows the drafted replies; Artifacts the worktree's documents (`Artifact`) in declared order, the picked one rendered
- **AND** Code shows the worktree, its header holding the open-in-editor verb where the task offers `code`; Diff the change (`board-diff`)
#### Scenario: The views read as tabs
- **WHEN** ABC-42's pane is open **THEN** the six tabs stand in one row under the card, the selected one underlined
#### Scenario: Documents named by a pattern
- **WHEN** ABC-42's worktree holds `plan.md`, `master-review.md`, `acceptance-report.md` and `task_context-api.md`
- **THEN** the Artifacts tab lists `plan.md`, `task_context-api.md`, `master-review.md`, `acceptance-report.md`, in that order
- **AND** it opens each one listed; a file matching no document's name or pattern is neither listed nor opened
- **AND** a document with a pattern lists each matching top-level file by name, the evidence folder its `report.json` alone
#### Scenario: Reading the session
- **WHEN** the human opens the Session tab **THEN** the session's terminal streams there, with the one message line under it and no second form
- **WHEN** no window holds the session **THEN** the tab says no window holds the session
#### Scenario: Reading the replies
- **WHEN** the human opens the Drafted review tab **THEN** it shows the drafted replies of the `round` command, or that none are drafted
- **AND** a person's or bot's block has an editable box and a checkbox; a reviewer's or unknown block has neither, an empty box no checkbox
- **AND** one select-all box and one Post selected button stand over the blocks; an edit lives in the tab until posted
- **WHEN** `review_replies.md` is written after the human last opened the Drafted review tab of that task
- **THEN** the tab wears the your-move mark
- **AND** an offer whose `part` names a tab, replies today, is not drawn on the card
- **AND** opening the tab clears the mark, and a later write brings it back; the last opening is kept in this browser only
#### Scenario: The editor from the Code tab
- **WHEN** ABC-42 offers `code` and its Code tab is open **THEN** the tab's header holds one open-in-editor button
- **WHEN** ABC-42 offers no `code` verb **THEN** the header holds no such button
### Requirement: One message line is docked under every tab
One message line SHALL be docked at the bottom of the pane
under every tab, the only control that tells the task's session something; Enter sends the line to that task's session alone and
clears it, and `Run` sits beside `Send` where the session's CLI has a shell escape. While the session works and the Session tab is not
open, its last non-blank screen line shows above the message line. With no window holding the session the line is disabled and says why.
#### Scenario: The message line under any tab
- **WHEN** the human types a line under Overview, Artifacts or Diff and presses Enter
- **THEN** it reaches that task's session and the line clears
- **WHEN** the session works and another tab than Session is open
- **THEN** its last non-blank screen line shows above the message line
- **WHEN** no window holds the session
- **THEN** the message line is disabled and says why
### Requirement: The message line stands under a question
While the open task needs input, the one message line SHALL stand directly under the question, not at the pane's foot.
It SHALL hold the focus when the task opens.
Each option the session wrote in `task_notes.md` (`option: <answer> — <cost>`, the pick on `pick:`) SHALL be a chip there, the pick marked.
A chip fills the line and never sends it.
A full commit sha in the question SHALL show its first nine characters, its hover the whole.
#### Scenario: The message line stands under the question
- **WHEN** ABC-42 needs input **THEN** the message line stands directly under the question and holds the focus
- **AND** the pane's foot holds no second message line
#### Scenario: Options stand as chips under the question
- **WHEN** the session wrote the options 3 and 5 and picked 5 **THEN** two chips stand under the question, 5 marked
- **WHEN** the human presses the chip 3 **THEN** 3 stands in the message line and nothing is sent
- **WHEN** the session wrote no option **THEN** no chip stands
#### Scenario: A commit sha shows nine characters
- **WHEN** the question names a full commit sha **THEN** its first nine characters show and the hover holds it whole
### Requirement: A task's Master facts are in its title's hover
The card's title hover SHALL read `Master reads refused: N` once the read gate refused a Master call for the task.
It SHALL read `You keep: …` and `Master holds: …` for the plan rights; both replace the unseen warning: no mark, control or legend row.
#### Scenario: Reads were refused
- **WHEN** the read gate refused 3 Master calls for ABC-42; **THEN** its title's hover reads `Master reads refused: 3`
- **WHEN** none was refused; **THEN** the hover has no such line
#### Scenario: A card names the rights you keep
- **WHEN** `mine` keeps `plan`, `replan` and ABC-42 has `replan` handed **THEN** its hover reads `You keep: plan` and `Master holds: replan`
### Requirement: A phase's count names the statuses it counts
A phase's hover SHALL list the distinct status words of the rows it counts, paused and stopped tasks included under their phase. The phase names stay.
#### Scenario: The human hovers a phase
- **WHEN** the human hovers deploy 3 and its rows read `deployed`, `deploy conflict` and `paused`
- **THEN** the hover lists those three status words
