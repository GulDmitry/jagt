# cold-prompts Specification

## Purpose
Holds how a prompt to a session idle past its cache goes to a fresh one; read it before changing how jagt wakes a session.

## Requirements

### Requirement: A cold prompt starts fresh
A session may stand idle for `orchestrator.agent.cacheLifetime` (default `1h`, `0` never). A prompt typed after that
SHALL be written under the brief in `task_context.md` and start a fresh session (`SessionRelay.relayUnderCold`).
Only then SHALL it be answered with one line, a hand-over: the message moved to a fresh session of the task, which is
working on it now, and the idle threshold.
#### Scenario: An idle session gets a prompt
- **WHEN** a prompt comes after the cache lifetime
- **THEN** a fresh session holds it, and the line shown says so, names the threshold and no failure
#### Scenario: jagt cannot relay
- **WHEN** the relay or the fresh start fails, or jagt is down
- **THEN** the prompt reaches the old session and a warning with its cause is logged
#### Scenario: The prompt passes
- **WHEN** the session was working, is within the cache lifetime, or no task owns it
- **THEN** the prompt passes
- **WHEN** it starts with `/` or holds a pasted image
- **THEN** it passes whatever the idle time

### Requirement: A session's idle time is its last sign
Idle SHALL count from `Session.idleSince`, the later of the session's halt and last sign (a hook, a tool use, a
session-log line; never a repaint), in every phase, an open turn included: a turn alive signs within the lifetime.
It never counts where the session has signed nothing. `Liveness.cold` is the one predicate every caller reads.
The record is persisted, so a restart of jagt never reads a cold session as warm.
The first read after the start stamps its start.

#### Scenario: jagt restarted while the session idled
- **WHEN** jagt restarted while the session idled past the lifetime
- **THEN** a prompt still goes to a fresh session

#### Scenario: An open turn silent past the lifetime
- **WHEN** a session whose turn is open has signed nothing for the lifetime and a prompt or relay comes
- **THEN** it goes to a fresh session

#### Scenario: The fresh session's first prompt is never relayed again
- **WHEN** a prompt arrives within the lifetime of the fresh session's first read, as its first one does
- **THEN** it reaches the model
- **WHEN** a prompt arrives before the fresh session's first hook
- **THEN** it passes: a fresh session starts the record over, so the old session's idle stamp is gone
- **WHEN** no hook has landed within the stale limit of the first read after the start, however old the previous transcript
- **THEN** the fresh session is not QUIET, and no stopped banner is raised for it

### Requirement: jagt says nothing into a cold session
A line jagt says into a session (`SessionTyping.say`) past the cache lifetime SHALL be written under the brief and
start a fresh session (`relayUnderCold`). The restart ask SHALL skip a cold session and log it: its report predates
the lifetime, so nothing a restart lost is newer.

#### Scenario: A line to a cold session
- **WHEN** jagt says a line to a session cold past the lifetime
- **THEN** the line is in `task_context.md` and a fresh session reads it; nothing is typed into the old one

#### Scenario: jagt restarts beside a cold session
- **WHEN** jagt starts and a running session holding an open turn is cold
- **THEN** it is not asked to repeat its report, and the skip is logged

### Requirement: A fresh start carries what the old session knew
Beneath the instructions in `task_context.md`, a fresh start SHALL carry, gathered without a model: the last report or
open question, the commits and changed files since the base (40 lines each), and the old transcript's path.
A fresh start replacing a session with no transcript SHALL carry the report and the git facts, and no conversation
or transcript path.
#### Scenario: A session with no transcript
- **WHEN** a fresh start replaces a session with no transcript
- **THEN** `task_context.md` holds the last report and the commits and files since the base,
  and no conversation or transcript path
#### Scenario: A round replaces a session the human talked to
- **WHEN** a round's fresh start replaces a session whose transcript holds the human's last words
- **THEN** `task_context.md` holds the round's instructions first, then the human's last words

### Requirement: A fresh start carries the old conversation
A fresh start SHALL also carry the last human prompts and model texts of the old conversation.
Those are newest kept within 16,000 characters, no tool input or output.

#### Scenario: A long conversation
- **WHEN** the old conversation holds more than 16,000 characters
- **THEN** the oldest are cut and no tool input or output appears

### Requirement: Notes stay current at a turn end
A turn end of an IN_PROGRESS task SHALL be refused once when `task_notes.md` is older than `orchestrator.agent.notesEvery`
(default `30m`, `0` never). Age counts from the later of the notes and the round's `task_context.md`.
The refusal asks for the notes rewritten within their cap. A turn end the refusal sent on is never refused again.

#### Scenario: Stale notes
- **WHEN** an IN_PROGRESS turn ends with notes 40 minutes old and `notesEvery` at 30m
- **THEN** it is refused once, asking for `task_notes.md` rewritten
- **WHEN** it ends again after that refusal
- **THEN** it is not refused

### Requirement: A fresh start waits for the human
A fresh start SHALL NOT close a window holding input the human typed and has not sent.
Nor SHALL it while the turn their own prompt opened is still open. The instructions stay on disk and the fresh start waits, logging
`fresh start waits`. It proceeds when neither holds on two consecutive reads, two seconds apart, the window is gone or the task is removed.
A read that fails keeps the wait and is read again.
#### Scenario: A round arrives while the human types
- **WHEN** a new round arrives while the window holds the human's unsent input
- **THEN** the fresh start waits until it is sent and the turn ends
#### Scenario: A round arrives during the human's exchange
- **WHEN** a new round arrives while the turn their prompt opened is open
- **THEN** the fresh start waits until that turn ends
#### Scenario: The window dies while the fresh start waits
- **WHEN** the window is gone or the task removed during the wait
- **THEN** the wait ends and a fresh session starts, or nothing where the task is gone
#### Scenario: A read that fails keeps the wait
- **WHEN** the window cannot be read while the fresh start waits, and the human is gone on the reads after
- **THEN** the wait stands through the failure and the fresh session starts

### Requirement: The human's own cold prompt never waits
A prompt the human types into a session cold past the lifetime SHALL start its fresh session at once: their unsent
input and the turn that prompt opened are no holds; an unanswered question of the old session is. The hand-over line
SHALL be shown only where a fresh session started, as `SessionRelay.relayUnderCold` reports.
#### Scenario: A human prompt starts a fresh session at once
- **WHEN** the human types a prompt into a session cold past the lifetime
- **THEN** a fresh session starts at once and the hand-over line is shown
#### Scenario: The fresh start does not happen
- **WHEN** the fresh start does not happen
- **THEN** the prompt reaches the old session, no hand-over line is shown and a warning with its cause is logged

### Requirement: A silent session is woken before the human is told
A session holding its turn with no report, working read or lift for `watchdog.staleAfter` SHALL show nothing new and ping nobody.
`ReconcileJob`'s session turn row says `silent` to a running session once, then hands over to a fresh one once, each given `watchdog.staleAfter`.
It then stops as `SILENT`: a jagt stop (`GUARD`) ending on the session's report, the Master's first.
A turn ended after a report or a nudge takes it too. A same-status report or a working read SHALL keep the attempts.
#### Scenario: The nudge and the relay bring nothing
- **WHEN** ABC-42's session ended its turn with no report and its process still runs
- **THEN** the card shows nothing new and jagt tells the session `silent` once `watchdog.staleAfter` passed
- **WHEN** `watchdog.staleAfter` passes with no report
- **THEN** jagt hands the task to a fresh session once, still showing nothing new
- **WHEN** `watchdog.staleAfter` passes again with no report
- **THEN** the task stops as `SILENT`: a jagt stop naming that its end is the session's report, never the problem colour
#### Scenario: The session was silent after its own report
- **WHEN** ABC-42's session reported, ended its turn and its process still runs
- **THEN** it is told `silent`, handed to a fresh session and stopped as `SILENT`, each after `watchdog.staleAfter`
- **AND** a report of the status ABC-42 already stands at, after the `silent` line or on the fresh session, starts none of the three again
#### Scenario: The session resumes and falls silent again
- **WHEN** a nudged session resumes, lands another status, then ends a later turn there with no report
- **THEN** the chain starts afresh from the `silent` line
#### Scenario: A hand-back waiting on its verification
- **WHEN** ABC-42 stands `VERIFYING`, its session idle past `watchdog.staleAfter` **THEN** no `silent`, no fresh session and no `SILENT` stop
#### Scenario: The session answers
- **WHEN** the nudge or the fresh session moves the task or asks **THEN** nothing is shown and no stop is set
#### Scenario: The human is typing in its window
- **WHEN** a draft sits unsent in ABC-42's window **THEN** nothing is typed over it

### Requirement: A prompt to a session past its context limit starts fresh
Where the session's last call held more context than `orchestrator.agent.contextLimit` tokens (default `150000`, `0` never),
a prompt SHALL start a fresh session. It is written under the brief in `task_context.md`.
The hand-over line SHALL name the context threshold. A session whose context is unread SHALL keep the prompt.
The limit SHALL be judged on the log of the session that sent the prompt, never on the newest log of the worktree:
a fresh session is not judged by the one it replaced.
#### Scenario: A prompt to a session past the limit
- **WHEN** a prompt arrives for a session whose last call passed `agent.contextLimit`
- **THEN** a fresh session holds it, and the hand-over line names the context threshold
#### Scenario: A prompt to a session below the limit
- **WHEN** the last call's context is below `agent.contextLimit`
- **THEN** the prompt goes to the running session
#### Scenario: The limit is off
- **WHEN** `agent.contextLimit` is `0`
- **THEN** no prompt is relayed for context size
#### Scenario: The context is unread
- **WHEN** the session's context is unread, or its log failed to read
- **THEN** the prompt goes to the running session and nothing is relayed
#### Scenario: The fresh session's first prompt
- **WHEN** a relay started a fresh session for the context limit and that session's first prompt reaches the prompt gate
- **THEN** the prompt goes through, whatever the replaced session's log holds, and no second fresh session starts

### Requirement: Fresh starts for the context limit are bounded
A task SHALL start at most `orchestrator.agent.freshStartCap` (default `10`; below `1` the default) sessions fresh for the context limit.
Past the cap no fresh session starts, the instructions stay written, and the task stops as `FRESH_STARTS`, its evidence naming the count.
The count starts again from zero once that stop is set.
A relay SHALL start no fresh session for the context limit less than a minute after the task's previous one, whatever the check says.
#### Scenario: A task past the cap
- **WHEN** ABC-42's sessions were started fresh for the context limit ten times, the cap is `10`, and an eleventh relay is due
- **THEN** no session starts, and the task stops, the card asking to lift the stop with the count `10` named
#### Scenario: A relay right after a fresh start
- **WHEN** a relay for the context limit finds ABC-42's session started fresh thirty seconds ago
- **THEN** no second fresh session starts, and the count stays as it was
#### Scenario: Other causes are not counted
- **WHEN** ABC-42's session starts fresh because its cache expired
- **THEN** the count for the context limit does not change

### Requirement: The badge's hover says when the cache goes cold
Where the move is the human's, `TaskView.coldAt` SHALL be the session's last sign (`Session.idleSince`) plus the cache lifetime.
The badge's hover SHALL say from it how long the session stays warm, or that an answer starts a fresh session; the board computes
the line when it renders, with no timer. `coldAt` is `0` where the runtime's cache never expires (`AgentTranscript.cacheExpires`),
the session signed nothing or the move is not the human's. The hover then has no such line.
#### Scenario: A question waits while the session is warm
- **WHEN** ABC-42 waits on the human and its session idled 40m of a 1h cache lifetime
- **THEN** the badge's hover says the session stays warm 20m more
#### Scenario: A question waits after the cache went cold
- **WHEN** ABC-42 waits on the human and its session idled past the cache lifetime
- **THEN** the badge's hover says an answer starts a fresh session
#### Scenario: No cache line without a human move or a lifetime
- **WHEN** `cacheLifetime` is `0`, its runtime's cache never expires, or ABC-42's move is not the human's
- **THEN** the badge's hover has no cache line
