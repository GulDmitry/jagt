## ADDED Requirements

### Requirement: A model role's result sits on its card
A card SHALL show one chip, `<glyph> <role>`, beside its status for each enabled model role whose check ended on the deploy's tip.
The glyph is ✓ passed, ✗ not met, ? asks, ! failed. A check still waiting, one ended by a decline and a disabled role show no chip.
A later deploy removes the chip. Its hover names the role, verdict, sha, environment and age.
#### Scenario: A check ended on the tip
- **WHEN** acceptance ended ABC-42's check not met on the deploy's tip **THEN** the card shows `✗ acceptance` and its status reads `deployed`
#### Scenario: A later deploy or a disabled role
- **WHEN** ABC-42 is deployed again **THEN** the card shows no chip until the new tip is checked
- **WHEN** the role is disabled **THEN** the card shows no chip of it
