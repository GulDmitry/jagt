## MODIFIED Requirements
### Requirement: A repository holding no work leaves the task
Where a task's repository has a request, each repository with no request that holds no work SHALL leave the task, the
primary one included (`RepoDeparture.leaveWorkless`); one the plan marks unaffected too.
A primary holding no request and no work yields its place to the first repository holding a request, then leaves.
A primary SHALL stay while an agent runs in its checkout, or while its window cannot be read: that read is logged with its cause.
A task's only repository SHALL stay.
#### Scenario: The primary holds no work
- **WHEN** ABC-42 works in `api` and `web`, only `web` has a request, `api` holds no work and no agent runs
- **THEN** `api` leaves ABC-42 and its next session starts in `web`
#### Scenario: Requests in the other repository
- **WHEN** a task's requests are all in repository B and repository A holds no change
- **THEN** B is its primary and the card groups under B
#### Scenario: An agent runs in the primary
- **WHEN** an agent runs in the checkout of `api`, the primary one holding no work
- **THEN** `api` stays until a later read finds no agent in it
#### Scenario: The window cannot be read
- **WHEN** the session's windows cannot be listed as `api`, the primary one holding no work, would leave
- **THEN** `api` stays and one WARN line `agent window unread` names the cause
#### Scenario: The only repository holds no work
- **WHEN** ABC-42 works in `api` alone and it holds no work **THEN** `api` stays on the card and nothing waits on a request from it

## ADDED Requirements
### Requirement: A request belongs to the project whose remote names it
`RequestProject` SHALL name the configured project whose remote holds the request's repository path, the host breaking a tie.
A project whose remote cannot be read SHALL judge nothing, and a refusal SHALL name it with its cause.
#### Scenario: One remote is unread
- **WHEN** no project's remote holds the request and the remote of `api` could not be read
- **THEN** the refusal ends `remote unread: {api=<cause>}`
