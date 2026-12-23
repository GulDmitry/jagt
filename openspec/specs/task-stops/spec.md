# task-stops Specification

## Purpose
Holds what stops a task suspected of looping and what ends the stop; read it before changing a stop or a lift.

## Requirements

### Requirement: jagt stops a task it suspects it is looping
`TaskStops` SHALL stop a task, its status kept, on any trigger since the last `lift`: `loopBreaker.stalledRounds` (3) relayed rounds running with one
`RoundKey`; a Master ship past `loopBreaker.ships` (4) within `autoReview.windowHours` that answered a round with a new key; a failed
verification, probe, not-ready plan or round, or a review round, sent back past `loopBreaker.rounds` (3) running in 24h. Counts derive from the log.
#### Scenario: Reworked plans are work
- **WHEN** ABC-42's plan is returned a fourth time and each of the three before answered a different plan
- **THEN** it is relayed and nothing stops
#### Scenario: Rounds that resolve nothing
- **WHEN** ABC-42 gets a fourth relayed round with the key of the three before: the same notes, head commit and `unit-tests` failing
- **THEN** nothing is relayed, the card asks `lift the stop`, and one notification names the rounds
- **AND** the key is the host's ids alone (threads, newest notes, head commit, failing jobs); wording never changes it, an unread key repeats nothing
#### Scenario: A new note resets the count
- **WHEN** ABC-42 shipped five times today, every round before a ship bringing a new key, and the Master would ship again
- **THEN** it ships, and nothing stops it
- **AND** a new thread, note or head commit restarts the `stalledRounds` count: two idle rounds, a note, two idle rounds count two
#### Scenario: Ships going round
- **WHEN** ABC-42 shipped four times today and no round before a ship brought a new key, and the Master would ship again
- **THEN** it presses nothing and the hover says `ships without a new note in 24h: 4`
- **AND** a ship answering no round counts only when pressed on the tree of the ship before
- **AND** nothing is pressed on the tree the last ship was pressed on, untracked paths included; a changed or unreadable one is due
- **AND** after three such ships, once !571 merged, a fourth is refused with no step recorded, so it never counts and nothing stops
#### Scenario: Ships of new work
- **WHEN** ABC-42 shipped four times today, each on a tree other than the ship before, and no round answered any of them
- **THEN** the Master ships again and nothing stops
#### Scenario: Red rounds running
- **WHEN** ABC-42's verification fails a fourth time with no other step sent between, or the Master returns it a fourth
- **THEN** nothing is sent, nobody is asked, it stops where it is, and the hover says `verify sent 3 rounds running in 24h`

### Requirement: A round counts only while it answers the report before it
A round SHALL count only while it answers the session report the one before answered.
Every stop SHALL append a line `{at, task, alias, trigger, status, evidence, steps}` to `stops.jsonl` beside
`state.json` (rolled at 1 MB), which `lift` leaves; `steps` is the newest 20 status changes and relayed rounds, newest last.
The reconcile job SHALL append `{at, task, alias, status, since, ceiling, reason, steps}` to `stuck.jsonl` once per `status` and `since`.
#### Scenario: A result outlives its round
- **WHEN** ABC-42's probes finish failed after you shipped it
- **THEN** nothing is relayed, reported, recorded or stopped, and the log says `verification outdated`; one on its own round is relayed as before
#### Scenario: A stop or a stuck task is logged
- **WHEN** ABC-42 stops after 22 status changes and 22 relayed rounds **THEN** one line is appended to `stops.jsonl`, `steps` its newest 20
- **WHEN** ABC-42 is `IN_PROGRESS` past its turn budget, no session or beat **THEN** one `NO_SESSION` line; none if `DONE`, stopped, held, `DEPLOYED`

### Requirement: A stopped task waits for your lift
Nothing unattended SHALL poll, relay into, read, answer, ship or deploy a stopped task, but the triage read, which
writes only the stop's hover. A job's `Watch` admits one only where it names the stop kind it ends.
#### Scenario: A nudge is left unsent while a task is stopped
- **WHEN** ABC-42 stands stopped with jagt's nudge unsent in its window
- **THEN** nothing presses Enter until the lift; the merged-request and ticket reads still run
#### Scenario: You press a verb on a stopped task
- **WHEN** you press `ship` or `deploy` on a stopped task
- **THEN** it runs, and the stop stands until you press `lift`, but a `deploy` lifts it once `DEPLOYED`
- **AND** a deploy any other origin presses is refused and lifts nothing, saying jagt stopped it and only a human presses it until `lift`

### Requirement: In act the Master decides a stop for a suspected loop
In `roles.master.mode: act` without `lift` in `mine`, a STALLED, SHIPS, ROUNDS, PACE, UNCHANGED_FAILURE or SILENT stop SHALL be asked of the
Master once (`MasterStopJob`). Its first line decides: `lift: <reason>` lifts; `return: <instruction>` lifts and answers the session with it;
Any other line or none leaves it yours; a stop a read ends ends on it.
#### Scenario: A looping task goes on
- **WHEN** ABC-42 stops on ROUNDS in `act` and the Master answers `lift: each round answered a new report`
- **THEN** the stop is lifted as the Master's and its count starts anew
#### Scenario: The Master returns the task
- **WHEN** it answers `return: fix the fixture, not the test` and the task is not waiting on a plan
- **THEN** the stop is lifted and the session is told the instruction as an answer
#### Scenario: The stop stays yours
- **WHEN** it answers `human: the tree is yours to judge`, answers nothing usable, or the stop is a PAUSE, a MISS or an ACCEPTANCE_FAILED
- **THEN** the card keeps `lift the stop` and the Master is not asked about that stop again
#### Scenario: One lift between yours
- **WHEN** the Master lifted ABC-42's stop and the task stops again before your lift or deploy
- **THEN** that stop is yours: the Master lifts one stop per task between your lifts or deploys
- **AND** your lift or deploy restores the Master's one, a deploy too where no stop stands
#### Scenario: The Master holds the stop
- **WHEN** ABC-42 stops on ROUNDS in `act` and the Master was not yet asked
- **THEN** the card is the Master's: `master review`, no badge, `lift` still offered, and nobody is pinged or notified of the stop
- **AND** once the Master was asked and left it, the card is yours: `lift the stop`
#### Scenario: A task the Master left
- **WHEN** the Master left ABC-42 to you, or read its round, and the task stops
- **THEN** the stop is yours and the Master is not asked

### Requirement: A stopped task is rung on the board
Each stop SHALL carry a kind, `stop.kind`. `PAUSE` is yours. `GUARD` is jagt's own loop guards and any stop only your lift ends.
`BROKEN` is a failed check or outside condition that a read ends, its advice never to lift.
A `GUARD` stop SHALL wear the `■` badge and the ring, its move line `lift the stop` and its short reason.
A `BROKEN` stop SHALL wear the `!` problem badge, no ring. The hover SHALL carry the evidence, the advice and the UTC time.
#### Scenario: A stopped task says why
- **WHEN** ABC-42 is stopped on SHIPS
- **THEN** its card reads `lift the stop — ships with no new note` on the `■` stop badge, its status ringed
- **AND** the hover shows the evidence, its trigger's advice, and when it stopped
#### Scenario: A failed check is not a jagt stop
- **WHEN** ABC-42 is stopped on CHECKS **THEN** its badge is the `!` problem badge and its status carries no ring
#### Scenario: A problem and a plan look different
- **WHEN** a run fails on ABC-42 and ABC-43 has a plan waiting for you
- **THEN** ABC-42 wears the `!` problem badge and ABC-43 the plain required badge, each with its own legend row
#### Scenario: A failed acceptance check is lifted like a guard
- **WHEN** ABC-42 is stopped on ACCEPTANCE_FAILED **THEN** its card reads `lift the stop` on the `■` stop badge, its status ringed

### Requirement: Your lift ends the stop
A human's `lift` or `deploy` SHALL clear a stop and restart its count. `CHECKS` and `INFRA` SHALL also end on a read listing the checks not
red ([infra-wait](../infra-wait/spec.md)). The reconcile job sets `INFRA` after two reruns, `UNCHANGED_FAILURE` or `BASE_RED` on a repeated
failure, and `MISS` or `ACCEPTANCE_*` from facts. A `lift` at `VERIFYING` ends a failure stop. Only SHIPS, STALLED, CHECKS, UNCHANGED_FAILURE
and INFRA stops count on a request; others stand.
#### Scenario: A new request replaces the one the stop was counted on
- **WHEN** ABC-42 was stopped on !571 and opens !573
- **THEN** the stop lifts, the count restarts, the sweep reads !573, and the log says `stop lifted` with `cause=new request`
#### Scenario: A stop on the usage limit ends on its reset
- **WHEN** ABC-42 stands `USAGE_LIMIT` on a `rate-limit-error` turn and its 5h window reset a minute ago **THEN** the next beat ends the stop
#### Scenario: Checks no read lists stop the task
- **WHEN** no read lists ABC-42's checks for three of its longest poll cadences
- **THEN** it stops on `CHECKS` quoting each cause the reads gave, and the next read listing them not red ends it
- **AND** while jagt's own reach is lost that clock is held

### Requirement: You pause a started task
`pause` SHALL stop a started task for you to look at: nothing of jagt runs on it, reads included, until your `lift`.
It is offered from IN_PROGRESS on, never to a stopped task, and is the human's in every Master mode.
The Master's `pause_task` pauses on your word alone, under the same offer.
The card reads `you paused` and `lift your pause`, never `jagt stopped`. A `deploy` you press lifts it; nothing else ends it.
#### Scenario: A paused task is left alone
- **WHEN** you press `pause` on ABC-42 at IN_PROGRESS
- **THEN** no job reads or moves it and nothing is relayed into its session, which keeps running, until you press `lift`
- **AND** the stop is neither logged as a warning nor notified
#### Scenario: A paused task says it is yours
- **WHEN** you press `pause` on ABC-42 at IN_PROGRESS
- **THEN** its card reads `you can lift the pause` on the `‖` badge, its hover `you paused this task; lift your pause to let jagt move it again`
- **AND** its status reads `‖ paused` with no ring, the header does not count it, its history ends with that step, and no word says `jagt stopped`
#### Scenario: Where pause is offered
- **WHEN** ABC-42 is NEW, PLAN_PENDING, DONE or already stopped **THEN** `pause` is not offered
#### Scenario: The Master cannot press pause
- **WHEN** the Master presses `pause` **THEN** it is refused
#### Scenario: The Master pauses on your word
- **WHEN** you tell the Master to pause ABC-42 at IN_PROGRESS "until the managers answer"
- **THEN** its `pause_task` stops ABC-42 as your `pause` does, the stop reading "until the managers answer"
- **AND** where `pause` is not offered, `pause_task` is refused and nothing is stopped

### Requirement: Triage reads a stop onto its hover
With `roles.triage.enabled` set, a stop SHALL be read once by the `triage` role (`StopTriagePanel`) through the Master's reader, its
spend the Master review's. Its answer SHALL be a line of the stop's hover, `triage reads: <who> — <class> (<family>), lift looks <safe|unsafe>`:
`<who>` one of `session`, `master`, `case`, `jagt` or `none`, `<family>` a `Defect-family` letter A to M or `unknown`. The read
SHALL press, send, notify and write nothing, to git or the code host included.
#### Scenario: A stop is triaged
- **WHEN** `roles.triage.enabled` is set and ABC-42 stops
- **THEN** the stop is read once, its hover gains a `triage reads: …` line, and the log says `stop triaged`
#### Scenario: Triage is unset
- **WHEN** `roles.triage.enabled` is not set and ABC-42 stops **THEN** nothing is read and the hover is the stop's own
#### Scenario: A lift ends the read
- **WHEN** you lift ABC-42's stop and it stops again **THEN** the line is gone with the first stop, and the second is read afresh
#### Scenario: A stop someone else holds
- **WHEN** ABC-42's stop stands while the task is paused or the Master holds the stop
- **THEN** it is not read until the Master leaves it
#### Scenario: The read fails
- **WHEN** the read of ABC-42's stop fails **THEN** the hover says `triage could not read: <cause>` and that stop is not read again
#### Scenario: Whatever triage reads, nothing moves
- **WHEN** triage reads ABC-42's stop as `lift safe`
- **THEN** nothing is pressed, notified or written to git or the code host, and the card still asks `lift the stop`

### Requirement: A repeated failure lifts on the next tier
`lift` is a stopped card's only lift verb. On an UNCHANGED_FAILURE stop it SHALL start the session fresh on the next rung of `agent.tiers`,
which may name another CLI. The work carries over through `task_notes.md`. Any other stop, and the last rung, lift as before.
The Master's `lift` is the same verb; nothing lifts on a rung unasked.
A repeated failure naming files the task changed none of SHALL stop on BASE_RED instead, which ends on a passing re-run of the verify command and lifts on its own rung.
#### Scenario: A repeated failure is lifted on the next tier
- **WHEN** ABC-42 stops on UNCHANGED_FAILURE on rung one, `sonnet` at `medium`, and `agent.tiers` holds `sonnet` at `high` next, and you press `lift`
- **THEN** the stop is lifted, its count starts anew, and the session starts fresh on `sonnet` at `high` with the same `task_notes.md`
- **AND** the title hover reads `session runs a rung up, on sonnet at high`
#### Scenario: A red base is named on the stop
- **WHEN** ABC-42's verification fails again in `src/Base.ts`, which its diff does not hold
- **THEN** the stop is BASE_RED, its evidence lists `src/Base.ts`, and its advice is to wait until the base compiles
#### Scenario: Any other stop lifts on its own tier
- **WHEN** ABC-42 stops on ROUNDS, or on UNCHANGED_FAILURE while its session runs on the last rung, and you press `lift`
- **THEN** the stop is lifted and the session is not restarted **AND** the card offers no second lift verb
#### Scenario: A lift verifies the same tree again
- **WHEN** ABC-42 stops on UNCHANGED_FAILURE, you fix what failed outside its tree (a stale cache), and press `lift`
- **THEN** its next hand-back of the same tree is verified again, never stopped on the earlier failure
#### Scenario: The tier is never sticky
- **WHEN** ABC-42 runs on rung two after a lift, and its session later starts again, or you press `lift` on its next stop
- **THEN** the next start is on its starting rung, and the record names no higher rung as running

### Requirement: A red base ends when the verify command passes
A `BASE_RED` stop SHALL end on `VERIFY_READ`: `BaseRedRecheckJob` runs the project's verify command again every 15 minutes while the stop stands,
for 3 days from the stop, and ends it on the first run that passes. The ending clears the failed tree's record, so the next hand-back is verified afresh.
A run that fails, or a stop older than 3 days, leaves the stop to a human's `lift`. `UNCHANGED_FAILURE` is never re-run: it is a judgement.
jagt's own `setupCommand` runs before the session starts ([task-start](../task-start/spec.md)), so a verify the job starts never precedes it.
#### Scenario: The base turns green
- **WHEN** ABC-42 stopped on BASE_RED because a module was not installed yet, and a later run of the verify command passes
- **THEN** the stop ends, the log says `stop voided by read` with `read=verify command`, and the next hand-back is verified again
#### Scenario: The base stays red
- **WHEN** the verify command still fails at the next run **THEN** the stop stands
#### Scenario: An old stop is left alone
- **WHEN** ABC-42's BASE_RED stop is older than 3 days **THEN** the command is not run again and the stop stands until a lift

### Requirement: An untaken round is relayed again
The round brief SHALL ask the session to name `round <tag>` in its report's message. The tag is the head of the round's digest,
none where a fact the round turns on is unknown. A round SHALL stay untaken until a report names its tag or one of its note ids.
A newer round or a `lift` also ends it. A sweep reading an untaken round again SHALL relay it and add no round to the trail.
#### Scenario: A round relayed while the session was mid-turn
- **WHEN** ABC-42's round is relayed, the session reports the round before without naming it, and the next sweep reads the same round
- **THEN** the sweep relays it again, and the trail still holds one round
#### Scenario: The report names the round
- **WHEN** the session reports with `round <tag>` in its message
- **THEN** the round is answered, and the next sweep reading it says it is unchanged
#### Scenario: An untaken round past its ceiling
- **WHEN** ABC-42's round stays untaken past its session turn's ceiling, its session idle after the nudge
- **THEN** `ReconcileJob` starts a fresh session once, told to take `round <tag>`
- **AND** on a second silence the task stops as `SILENT`, its evidence naming the untaken round

### Requirement: An instruction carries an untaken round
Any instruction written to the session's context SHALL carry the untaken round's brief beside its own text.
#### Scenario: A ship instruction after an untaken round
- **WHEN** ABC-42 holds an untaken round and a ship instruction is written to its context
- **THEN** the context carries the instruction and the round's brief, headed as the instruction to take, also after a fresh or carried start
