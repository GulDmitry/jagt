## ADDED Requirements

### Requirement: A project list in a prompt is capped
The routing prompt and the briefing SHALL cut each project's description at 300 characters and name the count cut.
The briefing SHALL list at most 50 other projects and name how many it left out.
The routing prompt SHALL list every project key, so the router can still choose any.
#### Scenario: A description past its cap
- **WHEN** a project's description holds 400 characters
- **THEN** the prompt shows its first 300 and "… 100 more characters"
#### Scenario: More other projects than the cap
- **WHEN** 52 other projects are configured
- **THEN** the briefing lists 50 and ends the list with "… 2 more projects"
