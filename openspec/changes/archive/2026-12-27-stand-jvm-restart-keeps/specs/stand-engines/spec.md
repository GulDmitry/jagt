## MODIFIED Requirements

### Requirement: A restart is an event of the stand
A restart SHALL be one of three: the JVM killed, the container or pod replaced, the image replaced on the old volume.
After each the board SHALL open on the state it held before, and a session SHALL re-enter with `--continue` and keep its conversation.

#### Scenario: The JVM is killed
- **WHEN** jagt's JVM is killed inside its container under `onStop: keep`
- **THEN** it relaunches and its tasks and sessions are back, the session's screen unchanged

#### Scenario: The pod is deleted
- **WHEN** the pod is deleted under `kind`, or the container restarts under `compose`
- **THEN** the session revives with `--continue` and its conversation is kept

#### Scenario: A new image on the old volume
- **WHEN** a new image starts on the old volume
- **THEN** the board opens on the old state
