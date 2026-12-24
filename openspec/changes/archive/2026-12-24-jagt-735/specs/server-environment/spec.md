## MODIFIED Requirements

### Requirement: jagt's image carries no project toolchain
jagt's image SHALL hold jagt, git, tmux and herdr, and no compiler, runtime or agent CLI of a project. An organisation builds its own image
`FROM` it, adding its projects' toolchains (`examples/agent-image.Dockerfile`); sessions run in that image.
#### Scenario: The shipped image
- **WHEN** a session runs in jagt's image with nothing added
- **THEN** no project toolchain is present, and a check needing one fails naming the missing tool
#### Scenario: An organisation's image
- **WHEN** an image built `FROM` jagt's adds a toolchain
- **THEN** every session started from it has that toolchain on its path

## ADDED Requirements

### Requirement: The server starter runs its sessions in herdr
`jagt.server.yml.dist` SHALL set `multiplexer: herdr`. The base image SHALL install herdr at the pinned release v0.9.5 from the asset
`herdr-linux-x86_64` or `herdr-linux-aarch64` and SHALL fail the build where the asset's SHA-256 digest differs from the one GitHub lists.
herdr's sessions SHALL live under `HOME` on the volume, and its server SHALL keep running across a jagt restart as tmux's does.
#### Scenario: The server starter runs its sessions in herdr
- **WHEN** the image starts with the server starter
- **THEN** every task's session is a herdr tab and survives a jagt restart
