## ADDED Requirements

### Requirement: A pod's OAuth MCP server signs in by the pasted redirect URL
The MCP mark's login window SHALL take the redirect URL a browser failed to load as one typed line, unchanged; no network path opens.
#### Scenario: The callback cannot reach the pod
- **WHEN** `acme tracker` needs authentication and its redirect to `localhost` fails in the person's browser
- **THEN** that URL, pasted under the login window, reaches the CLI unchanged and the server connects
