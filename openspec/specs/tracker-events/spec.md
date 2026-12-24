# tracker-events Specification

## Purpose
Holds what jagt writes to the tracker as a task goes and how a person approves it; read it before adding a tracker event or a tracker write.

## Requirements

### Requirement: A configured event writes to the tracker once per task
`tracker.events.<event>` SHALL name a `transition`, a `comment` and a `mode` for `taken`, `requestOpened`, `deployed`, `stopped` or `done`.
No event is set by default. `TrackerEventWatch` SHALL fire an event on the state write that reached it, for a task named after an item.
The comment fills `{ticket}`, `{link}` and `{reason}`. The task keeps one post per event, drafted or sent; that record gates it.
#### Scenario: A task is taken
- **WHEN** ABC-42 enters the state and `taken` names a transition and a comment
- **THEN** one post of `taken` is kept for it, its comment naming ABC-42
#### Scenario: A request opens
- **WHEN** ABC-42 gets its first request and `requestOpened` is configured **THEN** its post carries the request's link
#### Scenario: An event nobody configured
- **WHEN** ABC-42 is taken and `tracker.events` names no `taken` **THEN** nothing is kept and nothing is written
#### Scenario: An event reached twice
- **WHEN** ABC-42 reaches `taken` again, or the job runs twice **THEN** the tracker is written once
#### Scenario: A task is done
- **WHEN** ABC-42 is dropped as done and `done` is in `post` mode **THEN** its write is sent with no record, the task being gone

### Requirement: A write is a draft until a person approves it
A post SHALL be a draft in `draft` mode, the default. `approve-post` SHALL be offered only while a draft waits.
In `post` mode a post is kept approved. `TrackerPostJob` SHALL send every approved post; a write that did not land returns to a draft.
`done` in `draft` mode SHALL be refused at startup: a done task is dropped, so no draft can wait on it.
#### Scenario: A draft waits for a person
- **WHEN** ABC-42 reaches `taken` in `draft` mode **THEN** its post is a draft and nothing is written to the tracker
#### Scenario: A person approves
- **WHEN** ABC-42 holds a draft and you press `approve-post` **THEN** the draft is approved and the next job run sends it
- **AND** with no draft waiting, `approve-post` is not offered
#### Scenario: A post mode event is sent
- **WHEN** ABC-42 reaches an event in `post` mode **THEN** its post is kept approved, the next job run sends it and it reads posted
#### Scenario: A draft is read on its verb
- **WHEN** ABC-42 holds a draft of `requestOpened` **THEN** the hover of `approve-post` names the status it moves to and the comment it adds
#### Scenario: A write does not land
- **WHEN** the tracker did not take an approved write of ABC-42
- **THEN** its post is a draft again and one WARN line `tracker write failed` names the cause
#### Scenario: A done event in draft mode
- **WHEN** `done` names a write and its mode is `draft` or unset **THEN** startup refuses it, naming the key of its mode

### Requirement: The reading assistant writes, fenced to the one tracker
A write SHALL go through the assistant that reads, so jagt holds no tracker credential.
The call SHALL use the comment and transition tools of the one server `tracker.mcpServer` names, and no other.
An event name no event carries SHALL be refused at startup.
#### Scenario: The write tool is fenced
- **WHEN** the assistant writes ABC-42's post **THEN** it may add a comment and transition the item, and it may not delete or edit
#### Scenario: An event that would never write
- **WHEN** `tracker.events` names `finished` **THEN** startup refuses it, naming the events that exist
