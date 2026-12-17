# 0286 — Outside work comes through a taken issue

[← decisions](README.md) · rule: [`CONTRIBUTING.md`](../../CONTRIBUTING.md) · on [0225](0225-work-lands-on-a-release-branch.md),
[0227](0227-a-script-with-logic-is-java.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-17.

## Context

- People outside the maintainer's machine offer their own model budget; the work queue they could take from was private.
- Two people starting one item waste one budget; a comment saying "mine" gates nothing.
- GitHub may assign an issue to anyone who commented on it; an `issue_comment` run holds an issue-write token, a fork's author included.
- A concurrency group per issue runs one `/take` at a time.

## Decision

- **Outside work is an issue labelled `help wanted`**, written whole with no open question; the issue is its one home. A bug stays the maintainer's.
- **Items sharing a source package or a dependency are one issue**, taken by one person and landed by one request.
- **The maintainer assigns by default**: a contributor asks in a comment; `/take` (`take.yml`) is the optional self-service
  path, assigning the commenter only when nobody is assigned; `/drop` releases.
- **The assignee is the claim**: a contributor's agent reads it and starts nothing unless it names them.
- **Spec before code**: unless the issue names its change, the first request is a draft holding the `openspec/changes/` delta alone;
  code starts once the maintainer labels it `spec-approved`, a label a fork's author cannot set.
- **A session finds its step from GitHub's state alone** (assignee, branch, request, label), so any later session resumes it.
- **A request targets `release`** and is squash-merged; its issue closes when `release` reaches `main`.
- **Each `take.yml` step is one `gh` call**, its branch a workflow condition: 0227's one-call wrapper, no script.

## Rejected

- The Triage role per contributor, to self-assign: a grant per person, and two can still assign at once.
- `bdougie/take-action`: 55 stars, no push since 2024-04 (read 2026-12-17); the gate is two calls.
- A task copied to an issue and kept in both: two homes for one text.
- A Java claim task: a checkout and a JVM per comment for a two-call check.

## Reopen when

- Two people hold one issue, or a contributor's request is refused over a spec delta nobody approved.
