## Context

Decision 0276. Sources: skills overview [SO], skill best practices [BP], memory [MEM], context engineering [CE],
agent SDK [SDK], agent memory [AM], dreams [DR]; their links are in the decision.

## Ideology

- The specification is the single source of truth; every other text links to it or is checked against it (0276).
- Stability before features: jagt grows inside its current architecture, its terms and its features.
- Nothing new lands unasked: a new pattern, decision, concept or term is the owner's decision, taken before code.
- A fix never brings a new mechanism; one that needs one stops, so no fix breaks what already works.
- Deterministic beats judged: a check that fails on drift holds the rule, never a reader's memory.
- The rest of the ideology is AGENTS.md "First priority" and `docs/principles.md`; step 3.1 gives it one home.

## How we work

1. Every task, a bug or a request, starts from the template of `docs/defect-investigation.md`: `Spec` names the
   requirement or decision it continues, `Kind` its kind and sphere, `Holds` the existing mechanism it extends,
   `Terms` its glossary words ([`spec-changes`](../../specs/spec-changes/spec.md), "A task continues what exists").
2. A check resolves each field against the tree before the task reaches the board, at creation, a description
   rewrite or a draft's promotion.
3. A task needing anything new stops with a question to the owner; nothing of it is built until the owner decides.
4. The owner's decision becomes a `docs/decisions/` record and a spec change; only then do tasks continue it.
5. The refresh keeps the specification true first (the maintenance pass below), then every derived text.
6. The board shrinks before it grows: a sweep folds duplicates, closes what is done by a proven commit, and
   asks the owner about what needs something new.

## Levels

| level | file | loaded | limit | check |
|-------|------|--------|-------|-------|
| 0 | the `openspec/specs/` row of AGENTS.md | every session | `page-lines` 200 [MEM] | `page-lines` |
| 1 | `openspec/specs/README.md`, the index | when a task needs a capability | 200 lines [MEM] | NEW: in `page-lines`, `SpecIndexTest` |
| 2 | `openspec/specs/<capability>/spec.md` | when the index line matches | 200 lines, under 5k tokens [SO] | `page-lines` |
| 3 | a requirement and its scenarios | by anchor or grep | 500 characters of text | `SpecLimitsTest` |
| 4 | a decision, or a symbol in backticks | when the requirement names it | a decision 50 lines | `decision-lines` |

- A level states only what the level below cannot be found without; detail moves down and a link stays [AM].
- The index links every spec directly; its split, past 200 lines, is one level deep [BP].
- A capability is a folder named in lowercase words and hyphens, a noun phrase, 64 characters at most [SO][BP].
- A spec needs no table of contents: `grep '^### Requirement'` lists it, and a title is a full statement [BP].

## Index line and Purpose

- NEW: a Purpose is one line of 50 to 160 characters, in the third person, saying what the capability holds and
  when a reader needs it [SO][BP]. It carries no link: a neighbour is named by a requirement.
- NEW: the index is one table per domain, `| [<capability>](<capability>/spec.md) | <Purpose> |`, the cell equal
  to the Purpose character for character. `SpecIndexTest` fails on a missing, extra or differing row.
- The index's head links `docs/decisions/README.md`, `docs/rules/glossary.md` and `docs/principles.md`.
- The domains are the index's headings, in one order.

## Links

- A requirement: `openspec/specs/<capability>/spec.md#requirement-<title-slug>`, relative to the linking file.
- A decision: `docs/decisions/NNNN-<name>.md`. A symbol: its name in backticks, found by search, never a line number.
- Forward slashes only [BP]; every link and anchor is held by `DocLinksTest`.
- A fact is found by a link, then by grep. No vector store [SDK][CE].

## Source and derived

| source | holds |
|--------|-------|
| `openspec/specs/*/spec.md` | what jagt does |
| `docs/decisions/NNNN-*.md` | why |
| `docs/rules/glossary.md` | its words |

| derived | from | check |
|---------|------|-------|
| the index | each spec's Purpose | NEW `SpecIndexTest` |
| `docs/features.md` | capabilities and requirement anchors | `FeaturesTest` |
| `docs/practices.md`, `docs/rules/*.md` | `engineering` | `PracticesPageTest`, `EngineeringSpecTest` |
| `docs/principles.md` | `principles` | NEW, as `PracticesPageTest` |
| `docs/decisions/README.md` and its index pages | the records | `DecisionIndexTest` |
| `README.md`, the site | `docs/features.md` | `SiteTest` |
| `.claude/rules/` | `docs/rules/` | `rule-pointer-lines` |

A derived text is written by hand and fails its test on drift. One with no test is a link, not a copy.

## A task's link

`Spec:` is `openspec/specs/<capability>/spec.md#<Requirement title>` or `docs/decisions/NNNN-<name>.md`.

## The maintenance pass

The refresh runs it, the specification first. Its output is one `openspec/changes/` delta, reviewed before it folds,
so the specs stay as they were until then [DR].

1. Scope: the capabilities changed since the last refresh, most changed first [AM].
2. Merge: a requirement two specs state keeps one home; the other links its anchor [DR][MEM].
3. Prune: a requirement whose symbol is gone, or whose rename or migration has ended [BP][MEM].
4. Resolve: of two that contradict, the later decision's stands [DR].
5. Move down: a spec within five lines of its ceiling moves why into a decision and leaves the link [AM].
6. Words: every term is the glossary's, one per concept [BP].
7. Then the derived texts in table order, each until its test is green; AGENTS.md last.
