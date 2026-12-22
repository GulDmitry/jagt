## MODIFIED Requirements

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

### Requirement: The open task has its six tabs
The open task SHALL have the tabs Overview, Drafted review, Artifacts, Code, Diff and Session, in that order, in one row.
The selected one is underlined, the card's verbs apart; Code and Diff have no button. Overview: status history, newest first.
Session: the live terminal (`session-stream`) and the Keys row. Drafted review: the drafted replies. Artifacts: the worktree's
documents (`Artifact`) now, in declared order, the picked one rendered. Code: the worktree. Diff: the change (`board-diff`).
#### Scenario: The views read as tabs
- **WHEN** ABC-42's pane is open
- **THEN** the six tabs stand in one row under the card, the selected one underlined
#### Scenario: Reading the session
- **WHEN** the human opens the Session tab
- **THEN** the session's terminal streams there, with the one message line under it and no second form
- **WHEN** no window holds the session
- **THEN** the tab says no window holds the session
#### Scenario: Reading the replies
- **WHEN** the human opens the Drafted review tab
- **THEN** it shows the drafted review replies, read from the command whose `part` is `round`, or that none are drafted
- **WHEN** `review_replies.md` is written after the human last opened the Drafted review tab of that task
- **THEN** the tab wears the your-move mark
- **AND** an offer whose `part` names a tab, replies today, is not drawn on the card
- **AND** opening the tab clears the mark, and a later write brings it back; the last opening is kept in this browser only
