# 0391 — The code is divided into homes declared in `fitness.yml`

[← decisions](README.md) · rule: [`fitness`](../../openspec/specs/fitness/spec.md)
· terms: [glossary](../rules/glossary.md#ports-adapters-and-bounded-contexts)
· on [0209](0209-one-fitness-yml-declares-every-fitness-function-in-a-reserved-tree.md),
[0210](0210-fitness-is-an-included-build-with-its-own-boundary.md)

## Status

Accepted 2026-12-30 by the owner.

## Context

- The real-work days of 2026-12-29 and 2026-12-30 filed bugs from raw strings crossing classes, two readers of one file and roles named in core.
- No file said which package belongs to which part of the domain, so no check could hold one part to its rules.

## Decision

- **The core domain is Task Orchestration**: one context of three modules, lifecycle, turn-taking and stop.
- **13 contexts**: task-orchestration, plus supporting message-gateway, delivery, workspace, review, session-runtime, guarding,
  usage-and-cost, tracker-sync, plus generic notification, model-gateway, statechart-engine, release-and-install.
- **4 technical layers**: board, config-and-startup, host-and-os, build-governance.
- **8 plug-in families**: roles, jobs, agent-providers, trackers, code-hosts, channels, terminals, model-readers.
- **One kernel**: shared-kernel, the value objects every context speaks and core `task/text`.
- **Four patterns**: open host service with published language (the core contracts), conformist (every plug-in and supporting context),
  anti-corruption layer (each plug-in to its vendor), separate ways (build governance).
- **The list of homes lives in `project.contexts` of `fitness.yml`**; this record links it and copies none.
- Rules every move keeps:
  1. Core implements lifecycle, turn-taking, stop, reducers and decide functions in full.
  2. A port holds the contract only, with no IO; the implementation lives outside core.
  3. Every layer validates what it receives; none trusts the layer before it.
  4. Core names no role and no job; roles, jobs, agent providers and trackers are plug-ins.
  5. Every message between parties passes the gateway, matches a listed case with its reason and is logged; anything else is refused.
  6. The state machine guards every effect on state and refuses each transition it does not list.
  7. A refused, lost, duplicate, late or out-of-order message has a defined outcome; a silent drop is a defect.
  8. Core owns the abstract task, its statuses and stages; each tracker maps its own to them, totally.
  9. No home is a dumping ground.
  10. Strict beats lenient: an unlisted or unsupported case is a refusal or a named stop, never a guess.
  11. No scalar crosses a boundary: a value with domain meaning is a value object that validates itself on construction.

## Rejected

- Aggregates first, contexts later: an aggregate with no home has no rule to hold it to.
- Homes in a Java annotation or a package-info: a library check could not read them without naming the project.

## Reopen when

- A package fits no home without a dumping-ground one, or two homes share a reason to change.
