## ADDED Requirements

### Requirement: A session knows the repositories it may ask for
A task session's briefing SHALL list, by key alone, every configured project the task does not hold. It SHALL say that
such code is reached by asking for its key, never by a clone on disk. A task with no repository SHALL see every key.
#### Scenario: A task session starts
- **WHEN** ABC-42 in `web` starts and `jagt.yml` holds `web`, `api` and `docs`
- **THEN** its briefing lists `api` and `docs`, and no checkout path of theirs
#### Scenario: The task holds every project
- **WHEN** ABC-42 holds every configured project **THEN** its briefing says there is no repository to ask for
