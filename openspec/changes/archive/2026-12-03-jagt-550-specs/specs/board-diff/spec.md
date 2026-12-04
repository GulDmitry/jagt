## ADDED Requirements

### Requirement: The Code tab reads the worktree
The Code tab SHALL list the files of each repository of the open task's worktree, tracked or untracked and not ignored.
It SHALL show one file highlighted by its grammar and search the worktree's lines for a text. It reads on request, changes nothing, and its library
loads on first use, never with the page. A tree stops at 5000 files and a search at 200 lines, and the tab says so.
#### Scenario: Opening a task's code
- **WHEN** the human presses `code` on a task and no editor is configured
- **THEN** the Code tab opens with the worktree's files and one file highlighted
#### Scenario: A path leaves the worktree
- **WHEN** a request names `../x`, an absolute path, `.git` or a symlink whose target is outside the worktree
- **THEN** it is refused and nothing outside the worktree is read
#### Scenario: A file that is not text
- **WHEN** the human picks a binary file or one over 512 KB
- **THEN** the server answers its kind with no text, and the tab says it is not shown
#### Scenario: Searching
- **WHEN** the human searches `needle`
- **THEN** each line holding it, in any case, is listed with its file and number, and picking one opens the file there
