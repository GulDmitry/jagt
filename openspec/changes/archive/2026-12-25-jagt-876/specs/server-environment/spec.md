## MODIFIED Requirements

### Requirement: The server starter runs its sessions in herdr
`jagt.server.yml.dist` SHALL set `multiplexer: herdr`. The base image SHALL install herdr at the pinned release v0.9.5 from the asset
`herdr-linux-x86_64` or `herdr-linux-aarch64`. It SHALL fail the build where the asset's SHA-256 digest differs from the one GitHub lists.
herdr's sessions SHALL live under `HOME` on the volume, and its server SHALL keep running across a jagt restart as tmux's does.
#### Scenario: The server starter runs its sessions in herdr
- **WHEN** the image starts with the server starter
- **THEN** every task's session is a herdr tab and survives a jagt restart
#### Scenario: The pinned base holds herdr
- **WHEN** the image suite builds the app image on its pinned base **THEN** it refuses an image with no `herdr` or `tmux` on PATH
