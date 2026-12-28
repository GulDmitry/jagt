## MODIFIED Requirements

### Requirement: A session knows the repositories it may ask for
A task session's briefing SHALL list every configured project the task does not hold: key, about line when set,
repository path and base branch. It SHALL say such code is read through git on its base branch, never by a checkout
or a write. A project the change touches SHALL be asked for with `needsProject`. A task with no repository SHALL see every key.
#### Scenario: A task session starts
- **WHEN** ABC-42 in `web` starts and `jagt.yml` holds `web`, `api` and `docs`
- **THEN** its briefing lists `api` and `docs`, each with its repository path and base branch, and `docs` with its about line
#### Scenario: The task holds every project
- **WHEN** ABC-42 holds every configured project **THEN** its briefing says there is no repository to ask for
