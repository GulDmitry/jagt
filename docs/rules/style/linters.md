# The linter inventory

[← style](../style.md) · decision [0278](../../decisions/0278-one-aspect-one-linter-in-a-fixed-order.md)

Every rule of every link names its verdict once. [`linters.tsv`](../../../orchestrator-backend/gradle/linters.tsv) holds the exceptions;
the configs hold the rest. Nothing is copied here.

## The chain

An aspect belongs to the first link that checks it.

| # | link | config |
|---|------|--------|
| 1 | jagt's rules | `AGENTS.md`, `docs/rules/`, `fitness.yml` |
| 2 | the compiler: javac `-Xlint`, Error Prone defaults, NullAway | `jagt.conventions.gradle` |
| 3 | PMD 7.29.0, every rule of the eight Java categories | [`ruleset.xml`](../../../orchestrator-backend/gradle/pmd/ruleset.xml) |
| 4 | Checkstyle 14.4.0, every module | [`checkstyle.xml`](../../../orchestrator-backend/gradle/checkstyle/checkstyle.xml) |

## A rule's verdict

| verdict | meaning | where it stands |
|---------|---------|-----------------|
| on | the rule runs, at its default unless a property row says why | the config, no tsv row; a tuned rule has a row |
| owned | off: an earlier link or a PMD rule checks the same aspect | tsv, the owner in the last column |
| contradicts | off: the rule asks what a jagt rule forbids | tsv, the jagt rule in the last column |
| needs-config | off: the rule checks nothing until jagt supplies a pattern, a list or a header it has no use for | tsv |

- A PMD rule is on unless `ruleset.xml` excludes it; each exclusion has its tsv row.
- A Checkstyle module is on when `checkstyle.xml` configures it; each module outside it has its tsv row.

## Overrides of the chain

- Error Prone keeps a pattern it shares with PMD.
- PMD keeps `UnusedImports` and `EmptyCatchBlock` over Checkstyle.
- Checkstyle keeps Google's values for `LineLength` and `Indentation`; google-java-format owns the layout.
- PMD `CognitiveComplexity` runs at the number of the `cognitive-complexity` row.
- A `fitness.yml` row that checks what a rule checks is removed for that rule.

## The gate

- `LinterInventoryFitness` fails a malformed or duplicate row, an `on` row for a rule the config lacks and an off row for one it runs.
- It also fails a PMD exclusion without a row.
- A tool upgrade adds modules the test cannot see: list the new catalog, give each module its verdict, then bump.

## The board

ESLint (every core rule), Stylelint (`stylelint-config-standard` plus every other rule that needs no list, pattern or number) and html-validate
(`recommended` plus the rules it leaves out) lint the board's own files; `vendor/` is third-party code and stays out.

- [`board-linters.tsv`](../../../orchestrator-backend/gradle/board-linters.tsv) has the shape of `linters.tsv`; `on` rows are tuned rules.
- A rule is on unless its config turns it off; Prettier owns the layout aspects of the board's JavaScript, CSS and HTML.
- `BoardLinterInventoryFitness` fails a malformed or duplicate row, a verdict the config contradicts and an off rule without a row.
- `board/lint-pending.json` lists directories whose findings from rules new to the board are still warnings: a step fixes a directory and removes it.
  The last step empties the list and deletes it, `lint-pending.config.js` and the three lines importing it; the build then gates at zero.

