## ADDED Requirements

### Requirement: A dry GitLab case turns auto-review on in its starter
The desktop starter of a dry run SHALL set `autoReview.enabled` to true for a GitLab case alone.
The stand's `jagt` service SHALL put `<root>/bin` first on its PATH, so the `glab` shim resolves.

#### Scenario: A dry GitLab case turns auto-review on in its starter
- **WHEN** a dry desktop run starts a GitLab case
- **THEN** its `jagt.yml` holds `autoReview` with `enabled: true`, and a command case keeps it `false`
