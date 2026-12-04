# 0276 — The specification is the single source, reached by progressive disclosure

[← decisions](README.md) · rule: [`spec-changes`](../../openspec/specs/spec-changes/spec.md) · on [0176](0176-every-kind-has-a-ceiling.md)

## Status

Proposed 2026-12-02 by the owner's order; accepted with the commit landing its last step.

## Context

- 56 specs hold 579 requirements, and about 271 decisions hold the why. No single page leads to them all.
- The ideology has four homes: `docs/principles.md`, AGENTS.md "First priority", the Master's brief and a local file.
- Domains exist only as the 19 groups of `docs/features.md`. README, features and site are kept by hand.
- No build step writes Markdown. A derived text stays true only where a test fails on drift (`FeaturesTest`, `SiteTest`).
- Skills load in stages: metadata first, the body on use, linked files only when read
  ([skills overview](https://platform.claude.com/docs/en/agents-and-tools/agent-skills/overview)).
- An index loads at session start within 200 lines, and its topic files are read on demand
  ([memory](https://code.claude.com/docs/en/memory)).
- Agentic search comes first, and semantic search only if it is needed: it is less accurate and less transparent
  ([agent SDK](https://claude.com/blog/building-agents-with-the-claude-agent-sdk)).
- A memory's top layer stays small and links down. A wiki plus search scored 61 %, search alone 53 %, a wiki alone
  at best 48 % ([agent memory](https://www.anthropic.com/research/components-of-agent-memory)).

## Decision

- **The specification is the single source**: what jagt does is `openspec/specs/`, why is `docs/decisions/`, its words
  are the glossary. Every other text links to them or is checked against them by a test.
- **One entry point, each level linking the next**: AGENTS.md links `openspec/specs/README.md`, at most 200 lines,
  one line per capability with its Purpose, grouped by domain. From there it goes to a spec, a requirement, then a
  decision or a symbol.
- **Links and grep find a fact**. No vector store or embedding.
- **Derived means checked, not written**: a test fails when a derived text drifts from its source.
- **The ideology becomes a `principles` capability**, its page `docs/principles.md`, as `docs/practices.md` is
  to `engineering`. The ceiling `spec-capabilities` rises from 56 to 57.
- **A task's `Spec` names a requirement or a decision**, the level where a task continues something.

## Rejected

- A build task writing Markdown: every spec commit would rewrite derived files, and `SiteTest` already multiplies edits.
- A vector store: less accurate and transparent than links and grep, and a new third-party seam.
- The index alone, without search: it measured below a wiki plus search.

## Reopen when

- The index passes 200 lines after one split, or a measured lookup fails by links and grep.
