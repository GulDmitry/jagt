## MODIFIED Requirements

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
