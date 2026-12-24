# board-diff Specification

## Purpose
Holds the Diff and Code tabs reading a change and a worktree, and a plan's folded sections; read it before changing how the board shows code or plans.

## Requirements

### Requirement: The Diff tab reads a task's change
The Diff tab SHALL show each repository of the open task under its base. It shows the unified diff from that
base's merge-base to the worktree as it stands. Committed or not counts, untracked files too, ignored ones not.
The base is the one the editor diff reads. It reads on request, stores nothing and opens no editor. An added line is bold
with a bar, a removed line struck through, a header muted: the marks of a plan's changed lines. The code verb stays.

#### Scenario: Reading the change without an editor
- **WHEN** the human opens the Diff tab of a task whose worktree changed `a.txt`, committed or not, and added `b.txt`
- **THEN** it shows the base and the unified diff of both files
- **AND** an added line is bold with a bar, a removed line struck through, a header muted

#### Scenario: Two repositories
- **WHEN** the task spans two projects with different base branches
- **THEN** each repository is shown under its project's name and its own base

#### Scenario: A change too large to show
- **WHEN** a repository's diff is longer than the read's cap
- **THEN** the tab shows the diff up to the cap and says it was cut, and the rest is not sent to the page

#### Scenario: Nothing to diff
- **WHEN** the task has no repository yet or its worktree changed nothing
- **THEN** the tab says there is nothing to diff, apart from a read that failed, which names its cause

### Requirement: The Code tab lists the change and opens one file beside its source
The Code tab SHALL offer the files the Diff tab reads as a list, each with its added and removed line counts.
It opens one as the file's text before and after the change side by side.
It takes the change from the same read as the Diff tab, loads its library on first use and stores nothing. A cut diff says so.
#### Scenario: A change touching many files
- **WHEN** the human opens Changes in the Code tab of a task that changed two files
- **THEN** both are listed with `+added −removed`
- **WHEN** the human picks one
- **THEN** its old text stands beside its current text, the changed lines marked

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

### Requirement: A plan opens with what the human judges and folds the rest
`plan.md` SHALL open with an always-open summary: the idea, what was wrong, the acceptance criteria and the open decisions.
Each implementation section (files to create, `source -> target` mappings, repositories, the probes block) SHALL be a `<details><summary>` block.
The Artifacts tab SHALL render each such section collapsed and keyboard-reachable.
#### Scenario: A plan written, then opened
- **WHEN** a session writes ABC-42's plan **THEN** it opens with the summary and every implementation section is a `<details>` block
- **WHEN** the human opens the plan in the Artifacts tab **THEN** the summary shows and each section stands collapsed until pressed

### Requirement: A folded section shows its changes and is read as any other
The Artifacts tab SHALL mark a section's summary like a changed line when a line inside it changed or left since the last `approve-plan`.
jagt SHALL read criteria, repositories and probes inside such a section as it reads them outside one.
#### Scenario: A line changed inside a collapsed section
- **WHEN** a line inside a section changed, or left, since ABC-42's last `approve-plan` **THEN** that section's summary wears the changed mark
- **WHEN** only a line outside a section changed **THEN** the section's summary is plain
#### Scenario: Blocks inside a section
- **WHEN** the criteria, the repositories or the `probes` block sits inside a `<details>` section **THEN** jagt reads and runs it as outside one
- **WHEN** a list stands in a section under no heading of its own **THEN** it joins no section above it
#### Scenario: HTML that is no section
- **WHEN** a plan holds a `<details>` never closed, a `<summary>` holding a tag, or a `<details>` with an attribute
- **THEN** the Artifacts tab shows it as text and runs none of it
