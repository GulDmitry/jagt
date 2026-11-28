# The board is two rings too

[← ARCHITECTURE.md](../ARCHITECTURE.md): the board's own layers.

`board/` is HTML/CSS/JS, an app of its own that the jar carries a copy of, no build step and no external asset
([`docs/rules/design.md`](rules/design.md)). Native ES modules in three layers: `core/` holds the page's data and
calls without a node, `components/` draws from props alone, `ui/` owns the events, the dialogs and the one render;
`app.js` only wires them. The backend and the board meet only in `contracts/`
([0170](decisions/0170-the-board-is-its-own-app-behind-one-contract.md)). A component is Preact written with `htm`,
both in `vendor/` behind the import map ([0046](decisions/0046-the-board-renders-preact-components-with-no-build.md)).

| file | the question it answers |
|------|------------------------|
| `core/api`, `core/store`, `core/format`, `core/dom` | how the backend is called; what the page knows; the two clocks; a safe link |
| `core/grammar` | what a typed line means, before anything runs |
| `components/html`, `vendor/` | how a component is written; the libraries, pinned by `BoardAssetsTest` |
| `components/TaskList` | every task as a row, the human's own in a band on top |
| `components/Pane`, `components/Card`, `components/Meta` | the open task: its card, its verbs, its tabs |
| `components/JobsTable`, `components/ProjectChecks`, `components/Report` | the jobs by whom they serve; what reading a path found; a report's text, one renderer for the dialog and the round tab |
| `ui/render` | one repaint from the snapshot, and the one delegated click and submit on the board |
| `ui/selection`, `ui/tabs`, `ui/seen`, `ui/flags` | which task is open, which tab and what it read, what changed while closed, which tasks are flagged |
| `ui/header`, `ui/glance`, `ui/menu` | the chips above the board, the tab's title and icon, the Reports menu |
| `ui/launch`, `ui/projects`, `ui/addproject`, `ui/submit` | the New task and Add project dialogs, and their one submit path |
| `ui/jobs` | the jobs table inside the Jobs report, and its Run now |
| `ui/filters`, `ui/order` | what narrows and what re-orders |
| `ui/act`, `ui/inflight` | running one action: what is in flight, what it asks first |
| `ui/palette`, `ui/keys` | ⌘K's two tiers, and every key binding in one table |
| `ui/dialogs`, `ui/toast`, `ui/tips` | what opens over the board, what is said in passing, what a hover shows |
| `ui/legend`, `ui/legend/` | what every mark means, as the page's own elements — their one definition; `card` and `page` hold the rows |
| `ui/refresh`, `ui/interactions` | how the page learns a task changed; what the human pressed |
| `styleguide.html`, `styleguide/` | every component in every state, in both themes, from fixtures; `boardTest` loads it ([design](rules/design.md)) |

- **A component reads no module and calls nothing**: its facts arrive as props, its presses leave as `data-*`.
- **A module owns its own nodes** — never `getElementById` for another module's; one needing another to act takes a
  callback at wiring time (`palette.wire`, `header.onBarClick`, `toast.showLog`).
- **Rendering is pure and total.** A component is a function of its props, the grid is one keyed render, and no card
  carries a closure — a button carries `data-action`/`data-select` and `ui/render` delegates the one listener.
- **A new component gets its states in `styleguide/`** before the board uses it.
- **One answer per question.** One transport, one toast, one submit pipeline, one key table.
- **A board file over 150 lines is split by responsibility** (`board-file-lines`), not given a section comment.
