## ADDED Requirements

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
