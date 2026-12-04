## REMOVED Requirements

### Requirement: The image keeps its tmux across a jagt restart
**Reason**: How the image runs jagt is the image's, not a probe's.
**Migration**: See server-environment "The image keeps its tmux across a jagt restart".

## RENAMED Requirements
- FROM: `### Requirement: Pod readiness`
- TO: `### Requirement: The readiness probe holds traffic until the start is done`
- FROM: `### Requirement: Pod liveness`
- TO: `### Requirement: The liveness probe reads only jagt's own state`
