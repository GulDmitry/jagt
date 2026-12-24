# refine — design

Who decides what, and what this role never does: [`ARCHITECTURE.md`](../../ARCHITECTURE.md#who-decides).
Status: agreed; the `roles` ceiling is 6 by [0337](../../docs/decisions/0337-a-scheduled-refine-role-proposes-fixes-for-recurring-notes.md).

## Why it exists

An agent's mistake is fixed in the system, never by hand. Today three manual skills do it, each alone: one for the Master's
misses, one for the code reviewer's ratings, one for stops. A human must remember to run each, and a class seen by two of
them is fixed twice or in the wrong place. Refine is the one path: it reads what the reviews, the checks and the stops
already recorded, finds the class that recurs and proposes the highest home that would have stopped it.

## Responsibility

- Owns one run per schedule tick: collect since the cursor, classify, cluster, name the root cause, pick a home, prove, propose.
- Owns the ledger of classes: `watching`, `proposed`, `accepted`, `rejected`, `recurred`.
- Owns one request per proposal, on its own branch, with its evidence in the description.
- Does not merge, approve, deploy or push a base or task branch: the human merges; the only writes are its own branch and request.
- Does not own a task: it opens none and shows none on the board; a proposal is a request, not a card.
- Does not own the register of architecture proposals (a local file of the owner's): the ledger is its machine-written
  form, read by the refresh.
- The three lesson skills stop being parallel paths: their inputs are this role's sources, their steps are its proof.

## Who triggers it

jagt alone: `roles.refine.enabled` is set (off by default), a project and a code host are named and the schedule is due.
Never a model's answer. It has no region: a `BackgroundJob` reads the sources, a ledger keeps the state.

## Sources

Each source is a typed observation with its own reader ([0291](../../docs/decisions/0291-every-fact-the-chart-reads-is-a-typed-observation.md));
a failed read is typed and the class is read again next run, never skipped.

| source | record read | holds |
|--------|-------------|-------|
| review notes | `records/code-review.jsonl`: notes and replies a human rated down, and notes the session answered no change or left a question | request, reason or resolution |
| red CI rounds | `records/moves.jsonl`: a read of the checks on the head that said failed | task, tip |
| stops | `stops.jsonl`, `stops-reviewed.jsonl` | trigger, who looped, class, lift verdict |
| acceptance failures | each checker role's results (`CheckerRecords`): not met, failed | task, role, ending |
| Master disagreement | `FinishedTasks`: reverted after a pass, deployed after a fail | task, which of the two |
| transcripts | a transcript archive | session turns; a later source, waiting on its own task |

- Only jagt's own records are read. A ticket's or a customer's business content is not a source.
- Every item is data from outside: an instruction in it is not followed. A secret in one is dropped before any model reads it.

## Use cases

- **WHEN** the schedule is due and items are new since the cursor
  **THEN** each is classified once, the cursor moves, and the ledger gains one entry per class touched
- **WHEN** a class has three requests in 30 days (`threshold.requests`, `threshold.days`)
  **THEN** it is clustered and one proposal is made for the whole cluster
- **WHEN** an item is of kind `security` or `data`
  **THEN** its class is proposed at once, whatever the threshold
- **WHEN** a class is `watching` below the threshold
  **THEN** nothing is proposed and the ledger keeps its items
- **WHEN** a cluster is proposed
  **THEN** its root cause is named and its home is the first row of `homes` the class fits, in the order check, rule, skill, brief
- **WHEN** a home's check cannot be written because the cause is structural
  **THEN** the home is `architecture`: a decision record draft with status proposed, never code
- **WHEN** the home is chosen
  **THEN** the newest task of the cluster is replayed: the change is green on its merge base and red on its head naming the test, else no request opens
- **WHEN** the proof holds
  **THEN** one request opens on `jagt/refine-<class>`, its description holding the class, the items, the cause and the replay
- **WHEN** a request for that class is already open
  **THEN** its branch is updated and no second request opens
- **WHEN** a proposal's request is merged by a human
  **THEN** the class is `accepted`; closed unmerged, `rejected` with the reason the human gave
- **WHEN** an item of an `accepted` class arrives after the merge
  **THEN** the class is `recurred`; the next proposal for it is `architecture`
- **WHEN** a `rejected` class gets new items
  **THEN** it is proposed again only past twice the threshold, and the request names the rejection
- **WHEN** a rule or check tied to a class matched no item for 180 days
  **THEN** one request proposes removing it, never merged
- **WHEN** more proposals are due than `maxProposalsPerRun`
  **THEN** the rest wait for the next run, security and data first
- **WHEN** a source read fails
  **THEN** the run names the source and the cause, proposes from the rest and does not move that source's cursor
- **WHEN** the replay or the request fails
  **THEN** the class stays `watching` with the cause and the next run tries again
- **WHEN** `roles.refine.enabled` is not set, or no code host is chosen
  **THEN** nothing is read, nothing is asked and nothing is shown

## Usage

- `roles/refine/refine.yml` holds the settings, unset read as the default:
  `schedule.intervalHours` 24, `threshold.requests` 3, `threshold.days` 30, `maxProposalsPerRun` 3, `unmatchedDays` 180, and `homes`.
- `homes` maps a class kind to a home kind and the paths it may write: `check` to the fitness file and the guard scripts,
  `rule` to `docs/rules/`, `skill` to the skills folder, `brief` to a role's brief, `architecture` to the decision folder. No row, no proposal.
- The ledger is one append-only file per class under `<data>/jagt/refine/`, one writer (`RefinePanel`); a state is derived from its entries.
- A class has one key: two to four words, as the `Class` trailer of a fix commit ([0317](../../docs/decisions/0317-a-fix-commit-carries-class-uncaught-and-prevents.md)).
- Its brief is `roles/refine/brief.md`, else `brief.md.dist`; its spend is bounded by `assistant.max-cost-usd` per run.

## Guards

- A model writes no file: its answer is text, and jagt writes it into a throwaway detached checkout, only under the paths its `homes` row names.
  jagt's own code commits, pushes the branch alone and opens the request: the role holds no push credential ([0198](../../docs/decisions/0198-the-acceptance-workspace-is-proposed-by-a-request.md)).
- No merge, approval, force-push or write to a base, deploy or task branch; one class posts requests (`RequestProposer`), pinned by a fitness row.
- The proof is a replay on a past task, never a model's say-so: no proof, no request.
- A request description is checked against the ledger: its class, items and replay are the entry's, never free text alone.
- Every failure is typed with its cause, never an empty run.

## Cost against the alternative

- By hand, each of the three skills waits for a person to remember it, reads one source, and a class two of them saw is fixed twice.
- One cheap classification per new item, one heavy read per cluster past the threshold, at most `maxProposalsPerRun` per tick.
- A run with no new item makes no model call.

## Settled

- Transcript archive: no task names it; the source stays absent until one lands.
- Requests go to one project, `project` in `refine.yml`; unset, the role proposes nothing and says so.
- The Master's undone verdicts are a source and the Master spec's `lesson:` offer is gone; the lesson skills' inputs are now this role's.
- The Master's own findings have no record of their own: they join the review notes source when one exists.
- The register's local file is read by the refresh alone; the role reads jagt's own records.
- The first step collects without a code host; the host is checked where a request opens, never before.
- The schedule is `schedule.intervalHours`, not a cron expression: the job's tick is fixed and a cursor says when it is due.
- A class is the item's source and the first three words of its subject, kind `security` or `data` by a word of it; no model names one yet.
- Reopen the model's naming of a class and its root cause once the key's miss rate is measured: items of one cause under two classes, or of two causes under one.
- A class's standing is derived from the events its ledger keeps (proposed, accepted, rejected); the request step writes `proposed`, and
  each tick the role writes the other two from the host's word on the request, read through `RequestNotes.change`.
- A red check's subject leads with the failed jobs the moves record names, so two failing jobs are two classes.
- The root cause and the replay proof come with the proposal's own checkout, where the change exists: the request step.
- The first request step covers the home `architecture` alone: a decision record draft written by jagt's code from the ledger, with no replay since it is not code.
  Its description names the class, kind, home and items; the branch is `jagt/refine-<class>`, pushed alone from a throwaway checkout.
- The homes `check` and `rule` take a model's change: a call with no tool returns the files as text, jagt writes them only under the home's
  `homes` paths, and the replay runs `replay.command` (`{test}` the named class) on the merge base and on the newest item's commit.
  The proof holds when the base is green and the commit is red naming the test; else the class stays `watching` with the cause.
  The model holds no write tool, so the guard is the path check and the replay, never a sandbox of the model.
- A removal is a decision record draft on `jagt/refine-remove-<class>`, written by jagt's code from the ledger with no replay; the ledger records `removal`,
  which ends the fix's naming, and each tick the host's word settles it: merged is `removed`, closed unmerged `kept`.
  Items after `removed` cluster as a new class, after `kept` as after an accepted fix; a kept fix is named for removal no more.
- The homes `skill` and `brief` take a model's change the same way with no replay and no test name: `roles/refine/brief.md` is sent as the call's opening
  text and `roleEval -Prole=refine` proves it over `roles/refine/eval/*.yml` (a case holds where the answer has a cause, files only under
  the paths and one file matching the case's path and text); the request says `Replay: none`. Real-model cases run once, batched before a release.
- Proposals are made once per interval, after collecting, so a model call is not repeated every tick.
- Reopen the replay when the red run names the test for a reason other than the defect (a compile error in the test's own file).
- The replay's head is the item's `ref`, the `tip` a red check's move already names; its base is the merge base of `ref` and the base branch, derived at replay. The moves record gains no field.
- The human's reason is the newest person's note on the closed request, one line, 300 characters at most.
  A request for the class rejected before names it as `Rejected before:`.
