# 0310 — A read fence is an allow-list over a parsed command

[← decisions](README.md) · rule: [`guards`](../rules/guards.md) · on [0027](0027-a-headless-call-is-fenced-by-jagt.md),
[0285](0285-a-guarantee-has-one-gate.md), [0291](0291-every-fact-the-chart-reads-is-a-typed-observation.md)

## Status

Accepted 2026-12-23. Proposal 3 of the whole-project review (JAGT-850), register P13.

## Context

- `adapter/assistant` took 14 fixes in 8 defect families in the 30 days to 2026-12-22.
- Fence fixes: `git -C` hid a writing verb; a shell redirect passed; the repair refused a `git -C` read.
- A read-only session meets two fences. `RoundReadTools` gives the CLI 28 allow globs and 34 refusing globs.
  `ReadGate` judges the same line in jagt's hook with `GitReadLine`'s own option table.
- A glob matches a prefix and cannot place a verb, so each new shell shape is a bypass or a false refusal.
- `service/gate` reads command lines with 33 regular expressions in 9 classes.

## Decision

- **A command line is parsed once**, by `protocol/CommandLine.parse`, into a sealed result: `Simple` (its words),
  `Compound` (its simple commands) or `Opaque` with its cause.
  - An unquoted redirect, substitution, expansion, newline or open quote makes the line `Opaque`.
- **A read runs one `Simple` command**: `Compound` and `Opaque` are refused, never passed.
- **One table, `port/assistant/ReadVerbs`**: a program, its subcommand and the options each may take; a word no row
  names is refused.
  - `git -C <dir>` is a global option of the parse: the directory goes to the path check, the next word to the table.
- **One gate**: `ReadGate`, in jagt's hook, decides from the parse and the table.
  - A driver passes its CLI the programs of the table as a coarse allow and owns no row; the refusing globs go.
  - A read whose hook is not installed does not start.
- **Hard check**, three parts:
  - contract `ReadFenceContract`: one parameterized case per row of a command-shape corpus (read, write, redirect,
    `-C`, quoting, substitution, `;`, `&&`, a pipe), run through each driver's real fence; a fence fix adds its row.
  - property `metacharacter-refused`: an allowed line with any unquoted shell operator inserted is refused.
  - row `fence-single-table`: a scan for a quoted program glob in `adapter/assistant` and `service/gate` outside
    `ReadVerbs`, a ratchet at today's count falling to 0.
- Cost: one parser class, one table, one contract; no dependency; one day in four steps.

## Rejected

- A shell grammar library (tree-sitter through JNI): native binaries per OS and architecture in a one-file install,
  to parse a language of which a read may use the simple command alone.
- A longer block-list: the bypass is the next shape. A table per driver: two homes for one guarantee (0285).
- A sandbox in place of the fence: it bounds the harm of a command, the fence refuses the command; it is the
  `Sandbox` record's question.

## Reopen when

- A fence fix lands after the table exists, or a driver cannot run jagt's hook before a tool call.
- A read needs a pipe: `Compound` then gets rows of its own.
