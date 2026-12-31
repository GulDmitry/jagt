# The board's marks and elements

[← design](design.md)

## The marks

**A wait on you says why in a glyph, the same on a card and in the header** (`stop.kind`, `BoardStopKindsTest`): <!-- check: BoardStopKindsTest -->

| why | badge | state | counted in `.waiting` |
|-----|-------|-------|-----------------------|
| a plan or round to read, a verb to press | `.badge.required`, no glyph | `.status` | yes |
| broken: a red run, an outside condition (`BROKEN`) | `.badge.problem` `!` in `--danger` | `.status`, no ring: a read ends it | yes |
| jagt stopped it (`GUARD`) | `.badge.stop` `■` | `.status.stalled`, `--you` ring | yes |
| you paused it (`PAUSE`) | `.badge.paused` `‖` | `.status.paused`, dashed `--muted` | no |
| header | `.chip.bad`: a start cut short, a job failed, reach lost | `.chip.stalled` `■`: `act` stopped | `.chip.paused` `‖`: the board |
<!-- check: BoardStopKindsTest, stopKindGlyphs, badge-problem-danger, status-stalled-you-ring, paused-status-* -->

- card edge, 3px — `article.you` / `.agent` / `.ci` / none, a `.row`'s own left border; `.optional`, the quiet tier, drops the colour.
  <!-- check: card-edge-*, row-edge-* -->
- `.status` chip — the state in words, its age inside it; `.status.live` green: the work is on a shared branch. <!-- check: status-live -->
- `--you` ring, also `.mr-age.stalled` / `.repos.stalled` — nothing will look again on its own: a poll ended, or a guard.
  <!-- check: status-stalled-you-ring, stalled-mr-age-you -->
- `button.again` `↻` after its label, `--ok` border (a ring on the primary): it ran and what it did is live. <!-- check: again-border-ok -->
- `button.quiet` dashed `--muted` — pressed and changed nothing; ends when the card moves or it is pressed again. <!-- check: quiet-dashed -->
- dotted underline — `a.id`, `a.mr-age`, `a.task-link`: the text opens something. <!-- check: id-link-dotted, mr-age-link-dotted -->
- `.result` chip, `<glyph> <role>` — a role's result on the deploy tip: `.passed` ✓ `--ok`, `.not-met` ✗ `--muted`,
  `.asks` ? `--you`, `.failed` ! `--danger`. <!-- check: result-* -->
- `.checks`, 9px — `.green` a filled disc, `.red` a filled square, `.running` a hollow ring carrying the board's one
  `@keyframes` (`prefers-reduced-motion` safe); hollow means waiting everywhere, a said line or a retry pending.
  <!-- check: checks-*, css-keyframes -->
- `✓` on `.mr-age.approved`, or `.tick` closing `.repos`: approved. <!-- check: everyMarkClass* -->
- in a round's replies — `.block` head, its `.verdict` word green FIXED / `--you` a question / grey pushed back; `.quote` muted.
  <!-- check: verdict-*, quote-muted -->
- `.tabs` — an `--accent` underline means open, nothing else; a `.badge.required` `new` pill on the Drafted tab:
  replies since you last opened it. <!-- check: tabs-*, badge-required-you -->
- ⊘ closing `.status` — an action is kept from the task, the hover naming it; `button.withheld`, dashed `--muted`: that verb.
  <!-- check: BoardWithheldTest, withheldVerbDashedMuted -->
- `button.flag` ⚐/⚑ — flagged important, this browser only; its row leads its group, its `.flagged .alias` chip carries ⚑.
  <!-- check: none: the flag glyph and its group order are judged in the ux review -->
- bold `.row-title.changed` — its state moved since you last had it open. <!-- check: row-title-changed-bold -->
- `.doc .changed` bold with a left bar, `.doc .removed` muted struck — a plan line new, changed or gone since your approval;
  on a collapsed section's `summary`, a line inside it did. <!-- check: plan-line-* -->
- `button.row-verb`, a terminal glyph — a row's `onRow` verb, `primary` filled only where it is your move.
  <!-- check: none: which row verb is the move is judged in the ux review -->
- `.detail.problem` in `--danger` / `.detail.you` in `--you` — the card's own line: broken, your move. <!-- check: detail-problem, detail-you -->
- `.waiting` pill on `--you-bg`, in the header — how many cards interrupt you, pressed it filters to them (`is:mine`); a pause is not one.
  <!-- check: waiting-pill-ground, BoardStopKindsTest -->
- `button.chip.log` — a running model role, a `▸` before its name; `.on` in `--accent` while its log stands in the pane. <!-- check: chip-on -->
- `.badge.required` on `--you-bg` — the act waiting on you now; `.badge.optional` on `--chip-bg`, whenever you like.
  <!-- check: badge-required-*, badge-optional-* -->
- `.log-time` in `--muted`, UTC, newest first, `.log-line` blocks 6px apart, a wrapped line hanging 9ch under its time;
  `<UTC time> <level> <message> <fields>`, `.log-level` `--muted`; `.log-line.danger` a WARN or ERROR entry in `--danger`.
  <!-- check: log-*, logLineHangs -->
- `td.last.failed` in `--danger` — a job's last run failed. <!-- check: job-failed-danger -->
- toast edge, 3px — `.toast` `--ok`, `.toast.error` `--danger`: the verb ran, or was refused. <!-- check: toast-* -->
- a verb's key drawn after its name (`data-key`); `button.apart` muted at the row's end until hovered. <!-- check: apart-muted -->
- `details.overflow` ⋯ at a card's row end, its `.overflow-menu` listing the rare verbs with their keys, a rule between groups;
  a rare verb that is the highlighted move stands on the card instead. <!-- check: BoardOverflowTest -->
- `body.stale` at half opacity — the backend is gone and nothing on the page runs; `.chip.bad` says so. <!-- check: staleBoardHalfOpacity -->
- the tab's title `(n) jagt` and an icon — a red `!` something broke, else an amber dot something waits.
  <!-- check: none: the tab title and icon lie outside the page DOM -->
- absence — no dot, no tick, no badge: the expected state, the hover saying which. **Absence is the cheapest mark**:
  a fact earning neither height nor colour goes in `data-tip`, not `title`.
  <!-- check: none: whether a fact earns height or colour is judged in the ux review -->
- transient, no legend row — `#palette-state.ok`/`.bad`, a said line's wait. <!-- check: none: a transient mark has no legend row by rule -->

## The other elements

Every other `app.css` class, once: what it is, its token, when it shows. <!-- check: everyStyledClass*, everyClassIsDescribed* -->

| element | is | token | shows |
|---------|----|-------|-------|
| `.role-chips`, `.search`, `.menu`, `.grow` | the header: the role chips' slot, laid out as its children; the filter box; a button and the list it opens (Reports, the gear); a spacer pushing what follows to the row's end | `--panel`, `--accent` on focus | always; `.grow` in dialog feet too |
| `.phase`, `.count`, `.sep`, `.order`, `.clear-filters`, `.group-head`, `.shelf` | the phase bar: a filter per phase, its count (a group's too), the dot between items, the sort toggle, the reset; a project group's heading; `.shelf` is the closed `shelf N` group at the list's end, its heading wearing a shelved task's news mark | `--chip-bg` pressed, `--text`, `--muted` | the list's head; the reset while a filter is on |
| `.empty` | a place holding nothing: no task yet, a filter matching none, a phase at zero | `--muted` | nothing to show |
| `.selected`, `.pick`, `.row-line`, `.row-facts`, `.row-activity` | a row: the one the cursor is on, its button opening the task, its first line (alias, title, badge: the badge clips first), its second (status, age, project), the working agent's last screen line ending it, clipped to the row, whole in the hover | `--chip-bg` selected, `--accent` focus, `--muted` facts | every row; the last only while its agent works |
| `.keys` | the key hints under the list; the Session tab's key buttons | `--mono`, `--muted`, `--line` | always; a session window |
| `.card-top`, `.heading`, `.title`, `.meta` | a card's first line (alias, id, badge), its flag and title (16px in the pane), its fact line (status, request, checks, project) | `--muted` fact line | every card |
| `.actions` | a card's verb row, `data-group` `flow` before `tool` | `--muted` tool labels | a card with verbs |
| `.age` | how long a state has stood, inside its chip or the history | `--mono`, `--muted` | every status |
| `.open`, `.back` | on `main#board`: a task is open, and under 1200px its pane replaces the list; `.back` returns to it | — | under 1200px |
| `.history` | the open task's statuses, oldest first | `--mono`, `--muted` | the Overview tab |
| `.round`, `.screen` | the Round tab's drafted replies; a block holding a session's screen, a round or a diff | `--chip-bg`, `--mono` | the Session, Round and Diff tabs |
| `.drafts`, `.draft` | the Round tab's boxes: the select-all, a block's checkbox and author over its editable reply, the Post selected button | `--muted` author | the Round tab, drafted blocks a person or bot wrote |
| `.doc-names`, `.diff`, `.mermaid` | the documents to choose from; the Diff tab, per repository; a diagram, its source until drawn | `--accent` pressed, `--muted`, `--mono` | the reading tabs |
| `.dock`, `.peek`, `.say` | the pane's foot: the agent's last screen line, the form sending the session a line | `--bg`, `--mono` | a session window |
| `.log-scroll`, `.log-lines`, `.log-head`, `.log-filter` | a log: its scroll box, its entries, what precedes the first entry or its empty note; a role log's text filter, matching any field of an entry | `--muted`, the control edge | a log is shown; the filter on a role's log |
| `.under`, `.options` | the dock moved under the card's question; the answers the session offered, the pick `primary` | `--bg` | NEEDS INPUT |
| `.report-head`, `.dialog-foot`, `.due` | a dialog's title bar with its close; its foot, the state slot then the submit; `.due` shows the settings foot, which holds its height hidden | `--panel`, `--line` | every dialog; `.due` the settings restart foot |
| `.field`, `.field-row`, `.checkbox`, `.choice`, `.hint` | a form: a labelled input, inputs side by side, a labelled checkbox, a radio group of four options at most (`ui/choice.js`), a setting's default, set or required note | `--muted`, `--chip-bg`, `--accent` chosen | dialogs, the gear, settings |
| `.checks-list` | a new project's check lines, hidden when empty | — | adding a project |
| `.jobs`, `.job-id`, `.jobs-table` | the Jobs report: its table, a job's id, the body holding it, which hides the plain text | `--line`, `--chip-bg`, `--mono` | the Jobs report |
| `.muted` | secondary text | `--muted` | anywhere |
| `.legend`, `.legend-head`, `.legend-key`, `.legend-says`, `.legend-edge` | the Help legend: its heading, a row's inert samples, a row's meaning, a card edge drawn as a sample | `--line`, `--muted`, `--mono`, an owner's token on the edge | the Help report |
| `.scrolls` | on `#tip`: a hover taller than the screen takes the pointer, to scroll | — | a long hover |
| `.login` | the login page's form | — | signed out |
<!-- check: everyStyledClass*, everySelectorDesign*, everyClassIsUsed*, row-*, rowsHoldFourThingsAtMost,
moveLeadsTheVerbs, age-mono, settingsHeaderSharesTheGearHeaderInset,
everyStyleguideDialogKeepsItsLastControlInsideTheDialogInset -->
