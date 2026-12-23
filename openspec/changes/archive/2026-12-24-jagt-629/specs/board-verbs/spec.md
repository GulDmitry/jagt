## MODIFIED Requirements
### Requirement: Verbs come off the wire in groups
Per-task verbs SHALL come from `Move.actions()`, a row per `TaskAction.Group`; a hint's text lives in `command/CommandReference` alone.
A renamed verb still answers to its old spelling, unadvertised (`TaskAction.RENAMED`). A hint names the Session tab or a board verb, never `focus`.
#### Scenario: Which buttons change something
- **WHEN** the human reads a card's buttons
- **THEN** the top row moves the task on; the bottom row only looks; restarts wait behind the overflow
- **AND** the Session tab holds `refresh` (MCP `refresh_files`)

## ADDED Requirements
### Requirement: Rare verbs stand behind one overflow
A card SHALL lead its row with the highlighted move. Verbs marked `rare` SHALL stand behind one `⋯` overflow, each with its key.
A rare verb that is the highlighted move stands on the card. Keys and the palette run an overflow verb as any other.
#### Scenario: A deployed task is open
- **WHEN** a deployed task's card is open **THEN** `Restart agent` is behind the overflow, one press from the card, and `Revert` with it
#### Scenario: Revert is the highlighted move
- **WHEN** `Revert` is the highlighted move **THEN** it stands on the card, not behind the overflow
