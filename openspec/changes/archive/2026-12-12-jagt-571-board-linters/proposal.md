## Why

The board's JavaScript, CSS and HTML ran a curated ESLint set and no CSS or HTML linter; a rule without a verdict is an aspect nobody owns.

## What Changes

- The build lints the board with every ESLint rule, Stylelint and html-validate; `board/lint-pending.json` lists the directories whose new findings are still warnings.
- `gradle/board-linters.tsv` holds each rule's verdict outside "on"; `board-linter-inventory` fails a row its config contradicts.

## Capabilities

### New Capabilities

### Modified Capabilities

- `engineering`: the board's linter rules have verdicts.
