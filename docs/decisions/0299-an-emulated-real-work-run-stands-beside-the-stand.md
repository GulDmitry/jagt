# 0299 — An emulated real-work run stands beside the stand

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md)
· on [0073](0073-cases-are-the-humans-and-the-stand-comes-first.md), [0078](0078-a-stand-run-replays-without-a-model.md)

## Status

Proposed 2026-12-22, by the owner; accepted by the commit landing its runner.

## Context

- The stand (0073) runs scenarios written against jagt's frame; its replay (0078) repeats what a model once did.
- Both start from a well-formed task, so neither meets a ticket that is vague, contradictory, hostile or another project's.
- A defect of that kind shows as a human wait or a wrong end state in real work, and no suite reads either.

## Decision

- **An emulated real-work run** is a suite of its own beside the stand: jagt works example projects unattended, with live sessions.
- **Two example projects that interact**, each in its own repository, fixtures of the stand:
  - Python standard library only: no install step, no build daemon per worktree, nothing competing for jagt's Gradle cap.
  - An HTTP service with a numbered written spec and a versioned contract; a client pinning the contract version it was built on.
  - Seeded defects, and switches for a flaky, dying or hanging pipeline and a broken environment.
- **Nothing leaves the machine**: local bare repositories as remotes, the `command` code-host driver over each project's own
  pipeline and deploy scripts, a file tracker holding the tickets.
- **A case corpus** is data beside the projects. A case names how the ticket or event arrives, its track and projects,
  the reaction jagt must show, the end state and the requirement that owes it.
  - A case ending in a question the human alone can answer is a correct wait; the case carries the answer to give.
  - Its classes: badly written, contradictory, reversing and foreign tickets; planted instructions; wrong or hostile review
    notes; security breaches; bad plans; a red pipeline, a conflict, a silent session, a restart; two repositories in one task.
- **A watching session** drives the run: per step it reads the board, `state.json` and the logs against the case.
  - A divergence, or a human wait the case does not name, is a finding with its step and cause.
  - A finding is fixed at its cause: a defect with its regression test, or a requirement the spec lacks.
- **Server track first, desktop second**: the server starter runs with nobody at the board, so each wait there is a defect or a case's own.
- **It runs rarely**: by name after a release, beside other work; never in `test`, CI or the stand's own suites.
- **A dry run of one case without a model** proves the runner and the fixtures, and is the part a gate may hold.

## Rejected

- The stand's scenarios alone: they pin the frame's moves on input jagt's own authors wrote, never jagt's judgement of bad input.
- More recorded runs (0078): a recording repeats one model's past answers; the corpus asks what a model does now.
- A hosted tracker and code host: accounts, network and minutes per run for what files and a bare repository do (0073).
- Example projects on a build tool with a daemon: a daemon per worktree, and a contest for the machine's build slot.
- One example project: a task holding two repositories and a contract break across them are never reached.

## Reopen when

- A case class needs a code host or a tracker behaviour the `command` driver and a file cannot show.
- The run finds no divergence in three runs after releases: its cases move to the stand's scenarios and the run goes.
