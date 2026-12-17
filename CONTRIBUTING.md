# Contributing

[← AGENTS.md](AGENTS.md) · why: [0286](docs/decisions/0286-outside-work-comes-through-a-taken-issue.md)

Outside work comes from issues labelled `help wanted`, done by your agent CLI on your own model and tokens.
Any CLI, any model: it reads `AGENTS.md`, whose rules bind the work in full.

## You, the developer

1. Install JDK 25, git, `gh` logged in to your GitHub account, Node, `npm i -g @fission-ai/openspec@1.16.1`, and an agent CLI.
2. Fork `GulDmitry/jagt`, clone your fork, open your agent CLI in it.
3. Say: `take a jagt help-wanted issue`, or `continue jagt issue <n>` in any later session.
4. You choose the issue and answer your agent's questions. You wait for the maintainer twice: the spec, then the review.
   Your agent tells you which, and you say `continue jagt issue <n>` once the maintainer has acted.

## Your session

The session runs the step the table below finds, then the steps after it in order, each behind its check.
A check that fails stops the session and names its command; nothing works around it.
A question the issue does not answer goes as a comment on the issue, and the session stops.

### Where am I

Read in order; the first row that holds names the step.

| state | read | step |
|-------|------|------|
| no issue chosen | — | pick |
| you are not the assignee | `gh issue view <n> -R GulDmitry/jagt --json assignees --jq '.assignees[].login'` | take |
| no branch `issue-<n>` | `git rev-parse --verify issue-<n>` | branch |
| no request from it | `gh pr list -R GulDmitry/jagt --head issue-<n> --json number,isDraft,labels` | spec |
| a draft without the `spec-approved` label | the same read | stop: waiting for the maintainer's spec approval |
| a draft with it | the same read | code |
| ready, a review thread unanswered | `gh pr view <pr> -R GulDmitry/jagt --comments` | review |
| ready, nothing unanswered | — | stop: waiting for the maintainer's review |
| merged | `gh pr view <pr> -R GulDmitry/jagt --json state` | done |

### The steps

| step | command | goes on only when |
|------|---------|-------------------|
| upstream | `git remote get-url upstream \|\| git remote add upstream https://github.com/GulDmitry/jagt.git`; `git fetch upstream release` | the fetch exits 0 |
| pick | `gh issue list -R GulDmitry/jagt --label "help wanted" --json number,title,assignees --jq '.[] \| select(.assignees == [])'` | the developer names one number |
| take | `gh issue comment <n> -R GulDmitry/jagt --body "I'd like to take this."`: the maintainer assigns you; or `--body /take`, assigned at once when free | the assignee read above prints `gh api user --jq .login` alone; none yet: stop and wait; another: the issue is someone else's |
| branch | `git switch -c issue-<n> upstream/release`; never off `main` | `git merge-base --is-ancestor upstream/release HEAD` exits 0 |
| spec | the change the issue names; else write `openspec/changes/<name>/`, `openspec validate <name> --strict`, push, `gh pr create -R GulDmitry/jagt --base release --draft --body "Closes #<n>"` | stop: the maintainer labels the request `spec-approved` |
| code | open each file `AGENTS.md`'s "Read before you plan or change" row names; `./gradlew -q testsFor` per change | its commands exit 0 |
| finish | the last commit runs `openspec archive <name>`; a capability adds its `docs/features.md` line | `openspec validate --all --strict` exits 0 |
| land | `git fetch upstream release && git rebase upstream/release`; push; `gh pr ready` | `gh pr view --json baseRefName --jq .baseRefName` prints `release` |
| review | each comment: fix it, change nothing and say why, or ask; never implement one you think is wrong | every thread answered |

## What else holds

- `/drop`, or a comment asking the maintainer, releases a taken issue; one with no request for 14 days is released by the maintainer.
- One request per issue, base `release`; keep "Allow edits by maintainers" on: the maintainer may push a fix to it, so pull first.
- Commits inside it are free: it is squashed into one on merge. CI runs on it; a red is yours to fix.
- A contribution is licensed under the [Apache License 2.0](LICENSE), its section 5.
