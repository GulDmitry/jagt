# board-app Specification

## Purpose
Holds the board as an app of its own, its assets and catalogs; read it before changing how the backend serves the board.

## Requirements

### Requirement: The board is its own app
The backend SHALL name no board file: the jar carries a copy of `board/` and serves it as opaque files. The only coupling is `contracts/`:
`openapi.yaml` holds every `/api` route (the agent's and `/mcp` excluded) and the login's public paths, `board-events.schema.json` the event
stream (`WholeApplicationWiringTest`). `orchestrator.board.dir` SHALL serve a folder in the jar's place, a relative one against the root, so an edit
shows on reload.
#### Scenario: A route the contract lacks
- **WHEN** a controller maps a route under `/api` that `contracts/openapi.yaml` lacks
- **THEN** `WholeApplicationWiringTest` fails naming the route
#### Scenario: A folder served
- **WHEN** `board.dir` is `my-board` and the root holds `my-board/probe.html`
- **THEN** `GET /probe.html` answers that file, and an edit shows on the next request

### Requirement: The board owns its catalogs
The catalogs are the board's own, in `board/i18n/`. The backend SHALL serve `<root>/i18n/` as plain files; a catalog there overrides the
shipped one of the same code, and a language only the root has is listed in `<root>/i18n/index.json`.
#### Scenario: A catalog in the root
- **WHEN** `<root>/i18n/pl.json` holds a key and the board loads
- **THEN** Polish is offered with that key overriding the shipped one

### Requirement: The board passes an accessibility check
`boardTest` SHALL run axe-core on the board, its new-task form, its command palette, the styleguide and the login page.
It fails on a serious or critical violation.

#### Scenario: A serious violation
- **WHEN** a board view carries a serious or critical axe-core violation
- **THEN** `boardTest` fails naming the rule and the element

#### Scenario: A row's name
- **WHEN** a task row prints its alias, title and status
- **THEN** its accessible name is that text, and the checks, the stop and the change it does not print are its description

### Requirement: The board sorts in English and asks only catalog keys it holds
No board script SHALL compare, sort or format in the browser's locale: `localeCompare` and `Intl` constructors take a literal locale.
`en.json` SHALL hold every key a script or page asks for, and no other. Each legend row SHALL carry its own key.
#### Scenario: Aliases are compared
- **WHEN** two aliases are compared in a browser of any locale
- **THEN** their order is the English numeric one, `p2` before `p10`

#### Scenario: A key is missing
- **WHEN** a board source asks `t()` or a `data-t*` attribute for a key `en.json` lacks
- **THEN** the board's catalog test fails naming the key

#### Scenario: A task has no project yet
- **WHEN** ABC-42 still plans in its scratch folder beside tasks of two projects
- **THEN** the board renders, ABC-42 in an unnamed group after the project groups

### Requirement: No mark is told apart by colour alone
Two marks in one Help legend row SHALL differ in shape or glyph.
A control's edge SHALL be at least 3:1 on `--panel` in both themes ([design.md](../../../docs/rules/design.md)).
#### Scenario: The legend in greyscale
- **WHEN** the human opens `Help`
- **THEN** every pair of marks in a row differs in shape, glyph or text
- **AND** a failed checks dot is a square, a passed one a disc, a deployed verb ends in `↻`, a log chip starts with `▸`
#### Scenario: The Drafted tab
- **WHEN** replies were drafted since the human last opened the Drafted tab
- **THEN** the tab carries a `new` pill and no other tab wears a coloured underline

### Requirement: Every mark class has a design line and a legend sample
A class of `app.css` carrying a semantic colour, a dashed or dotted line or a glyph SHALL be named in `docs/rules/design.md`.
It SHALL also have a sample in the Help legend. Every selector `design.md` names SHALL exist in `app.css`.
#### Scenario: A mark class without a line or a sample
- **WHEN** a class with a colour, border or glyph is added to `app.css` with no `design.md` line or legend sample
- **THEN** `DesignMarksTest` fails naming the class
#### Scenario: A selector design.md names is gone
- **WHEN** `design.md` names a selector `app.css` no longer holds
- **THEN** `DesignMarksTest` fails naming the selector

### Requirement: A failed render is not an unreachable backend
The board SHALL toast a failed read of the state as an unreachable backend and a failed render as a render failure naming its cause.
#### Scenario: Rendering the state throws
- **WHEN** the state is read and painting it throws
- **THEN** the toast names a render failure and its cause, never an unreachable backend

#### Scenario: The state cannot be read
- **WHEN** the read of the state fails
- **THEN** the toast says the backend cannot be reached, with its cause

### Requirement: A folder the root lacks is served without a warning
Each folder the backend serves from the root (`i18n/`, `board.dir`) SHALL be registered with a trailing slash, whether or not the folder exists yet.

#### Scenario: A root without an i18n folder
- **WHEN** the root holds no `i18n/` folder and the backend starts
- **THEN** the folder is registered as a location ending in `/`, so Spring appends none and logs no warning
