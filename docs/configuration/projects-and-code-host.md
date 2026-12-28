# Keys: projects and the code host

[← configuration](../configuration.md)

Every key below shows its shipped value and what it means. A commented key is off until you write it.

```yaml
orchestrator:
  # ── Your repositories ──────────────────────────────────────────────────────────────────────────────────────
  # The only section with no default. `deploy` merges a task into `deployBranch`, which must differ from
  # `baseBranch`, or jagt refuses to start.
  projects:
    # <p>: a project's name; a key written below it reads as `projects.<p>.<key>`
    my-project:
      path: /absolute/path/to/base/repository   # used as is when it exists; nothing is cloned there
      # url: https://example.com/team/repo.git   # cloned into <data>/projects/<project> where `path` is blank or missing;
      #                             # fetched before each task starts; the clone CLI's own credentials; a failure marks the board's head
      # localFiles: /path/to/local-files   # the folder `worktree.copyGlobs` copies from into every new worktree (an .env a clone lacks);
      #                             # blank = the project's path
      baseBranch: origin/main       # tasks are cut from here; jagt never pushes to it
      deployBranch: dev             # omit to disable deploy for this project
      # baseByMarker: {hotfix: origin/production}   # a ticket label to the base its task is cut from and its request targets; unset, `baseBranch`
      # labels: [proj, my-project]  # ticket labels suggesting this project where `do` names none
      # about: "the Java backend behind the customer portal"   # what this repository IS, in one line, for
      #                             # placing an item no label places; its path is used where you write none
      # verifyCommand: ["./gradlew", "test"]   # jagt runs it in the worktree before a hand-back reaches you;
                                               # a failing run goes back to the agent, never to your IDE
      # verifyMinutes: 20   # minutes the verify command may run before jagt stops it; 20 where you write none
      # requiredChecks: [e2e]   # names a verify run must leave output of, and CI jobs a ship must not leave unverified; a
                                               # hand-back or ship lacking one is refused as a failed check naming it; empty where you write none
      # reportTemplate: [Behaviour, Decisions, Risks, Evidence, Not done]   # sections a hand-back report carries, written into the request
                                               # description in this order; a hand-back missing one is refused naming it; empty where you write none
      # setupCommand: ["sh", "-c", "cp -al ../node_modules ."]   # run once in every new worktree of this project, after
                                               # `worktree.copyGlobs` and before the session starts; {branch} and {worktree} are filled;
                                               # a non-zero exit or the limit fails the start, no session opens
      # teardownCommand: ["docker", "compose", "down", "-v", "--remove-orphans"]   # run in a task's worktree before jagt removes it;
                                               # a non-zero exit or the limit logs one WARN and the removal goes on
      # installCommand: ["npm", "ci"]   # run in the project's own checkout once for each commit its base branch reaches, never per worktree;
                                               # a registry answering 401 or 403 marks the board's head and stops no start
      # installFolders: [node_modules]   # what it fills, cloned into every new worktree before the session starts
      # setupMinutes: 20    # minutes the setup command may run before jagt stops it; 20 where you write none
      # companions: [specs] # projects every task started on this one also works in, one worktree and one request each
      # approvedDesign: "design-approved"  # regular expression a ticket label matches in full: such a task starts with no plan gate; unset, autoplan decides
      # reproduce: true   # a bug task's session reports whether it reproduced before any code; not_reproducible stops the task; unset, off
      # credentialChecks:   # read-only commands, run at start, daily and before a session of this project starts; only the exit
      #   - name: npm registry   # code is read, never a credential; a failing one marks the board's head and holds the project's sessions
      #     command: ["npm", "view", "@scope/package", "version"]   # run in the project's folder, so its own .npmrc applies
      #     renewedBy: "npm login --scope=@scope"   # what renews the credential, shown on the mark
      # humanPaths: ["**/auth/**", "**/*secret*"]   # in `roles.master.mode: act`, a task changing a path these globs
      #                             # name is shipped and deployed by you alone; the Master's log names the path
      # protectedPaths: ["ci/**", ".github/CODEOWNERS"]   # globs of paths no session of this project changes: a write is refused
      #                             # at the tool gate, and a hand-back whose diff changes one stops the task (PROTECTED_PATH); none by default
      # specs:                      # where the hand-back gate and the ship read this repository's OpenSpec changes
      #   path: specs/openspec      # a folder named openspec, relative to its repository; blank = openspec
      #   project: my-specs         # the project whose repository holds it, which a task must hold a worktree of; blank = this one
      #   covers: ["src/**"]        # globs of this repository's paths the specs describe; a task whose diff here touches none owes no change; every path where unset

  # ── The code host ──────────────────────────────────────────────────────────────────────────────────────────
  # What jagt reads a deploy's pipeline through; never guessed from a host name. The CLI or command holds the credential.
  # codeHost: github        # github (default) | gitlab | command | none | replay. Under a project, `codeHost` wins over this one.
  #                          # `none`: ship pushes the branch alone, opens no request, and the deploy is next. `replay`: beside `agent.cli: replay`.
  #                         # none: no pipeline is read, a deploy settles without one
  # codeHostMcpServer: ""   # the name `claude mcp list` gives the connector of your code host; blank judges none, and a project's own wins
  # Per project, beside `path`:
  #   remote: origin                          # the git remote branches are shared through; none: a repository kept on this machine
  #                                           # (worktrees cut from the local base, nothing fetched or pushed; codeHost must be none)
  #   codeHostName: git.example.com           # the host, where the remote does not name it (a self-hosted GitLab, GitHub Enterprise)
  #   pipelineCommand: ["ci-state", "{sha}"]  # codeHost command: run in the project's directory, prints success | failed | running | none | unknown
  #   retryCommand: ["ci-rerun", "{pipeline}"]  # optional: re-runs a pipeline that died on infrastructure
  #   closeCommand: ["ci-close", "{request}"]   # optional: closes the open request at {request}, for `remove-repo`
  #   requestLabels: {opened: [from-agent], merged: [clean-merge], stopped.ships: [stuck]}  # optional, github and gitlab: labels jagt sets on a request: `opened` when it creates one, `merged` when no round asked a change, `stopped.<trigger>` (lower case, e.g. `stopped.rounds`) when its task stops; none by default
  #   notesCommand: ["ci-notes", "{request}"]   # optional: prints the ids of the request's unresolved review notes, one per line; unset = none, so a round is never read as a repeat
  #   awaitingCommand: ["ci-awaiting", "{remote}"]   # optional: JSON array of {url,title,author,headSha} awaiting review; unset = none
  #   changeCommand: ["ci-change", "{request}"]      # optional: JSON {title,description,baseBranch,headSha,diff}
  #   postCommand: ["ci-post", "{request}", "{replyTo}"]   # optional: posts the note, its text the last argument, prints its id
  #   reviewBots: ["ci-helper"]                      # optional: accounts that are bots, beside the host's own word
  #   loginCommand: ["ci-login", "--web"]       # optional: what the board's `login` opens when pipelineCommand exits 77 (signed out)
  #   ship:                                     # optional: who pushes the task's branch and opens its request
  #     by: jagt                                # session (default): the session does both. jagt: the session only commits and reports;
  #                                             # jagt pushes and opens the request, and the tool gate refuses the session's push and host write
  #     template: .github/pull_request_template.md   # a file of the repository: the request's description, {key} {title} {branch} replaced; none = the title alone
```
