## MODIFIED Requirements

### Requirement: The code host is chosen
jagt SHALL read a deploy's pipeline through the driver `codeHost` names, a project's key over `orchestrator.codeHost` over `github`. The drivers are
`github` (`gh`), `gitlab` (`glab`), `command`, `none` and `replay`. jagt MUST NOT guess the kind from a host name or an address, and the agent
chosen by `agent.cli` selects none. `replay` reads every commit green and re-runs nothing. A CLI or command holds the credential, jagt none.

#### Scenario: A host the name does not give away
- **WHEN** `projects.proj.codeHost` is `gitlab` and the remote is `git@git.example.invalid:acme/shop.git`
- **THEN** its pipelines are read through `glab` on `git.example.invalid`
- **AND** where neither the project nor `orchestrator` names a `codeHost`, they are read through `gh`

#### Scenario: A host the remote does not name
- **WHEN** `codeHostName` names the host where the remote does not
- **THEN** `gh` is told the host with `-R <host>/<owner>/<repo>`, and `glab` keeps a port the remote has in `--hostname`

#### Scenario: An enterprise host
- **WHEN** the remote is `git@ghe.example.invalid:acme/shop.git` and `codeHost` is `github`
- **THEN** `gh` is run with `-R ghe.example.invalid/acme/shop`

#### Scenario: Any provider
- **WHEN** `codeHost` is `command` and `pipelineCommand` is `["ci-state", "{sha}"]`
- **THEN** it runs in the project's directory with the deploy commit, and `retryCommand` gets that sha as `{pipeline}`
- **AND** what it prints, one of `success`, `failed`, `running`, `none`, `unknown`, is the pipeline
- **AND** anything else leaves the deploy open as unread, naming `pipelineCommand`

#### Scenario: A command reads one commit
- **WHEN** `pipelineCommand` prints `failed` **THEN** no branch is read: no WARN, no lost reach, the verdict stays red

#### Scenario: No code host
- **WHEN** `codeHost` is `none` **THEN** no pipeline is read and the deploy stands as for a repository with no code-host address
