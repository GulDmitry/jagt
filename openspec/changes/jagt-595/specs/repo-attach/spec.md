## MODIFIED Requirements

### Requirement: A session knows the repositories it may ask for
A task session's briefing SHALL list every configured project the task does not hold: its key, its about line when set,
its repository path and its base branch. It SHALL say that such code is reached by asking for its key, never by a clone
on disk. A task with no repository SHALL see every key.

#### Scenario: A task session starts
- **WHEN** ABC-42 in `web` starts and `jagt.yml` holds `web`, `api` and `docs`
- **THEN** its briefing lists `api` and `docs`, each with its repository path and base branch, and `docs` with its about line

#### Scenario: The task holds every project
- **WHEN** ABC-42 holds every configured project **THEN** its briefing says there is no repository to ask for
