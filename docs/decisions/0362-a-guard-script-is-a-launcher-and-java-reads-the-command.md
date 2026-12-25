# 0362 — A guard script is a launcher; the module `guard` reads the command

[← decisions](README.md) · rule: [`guards`](../rules/guards.md) · on
[0230](0230-contributor-guards-are-tracked-shell-the-loop-the-backlog-and-the-owners-limits-stay-private.md),
[0285](0285-a-guarantee-has-one-gate.md), [0310](0310-a-read-fence-is-an-allow-list-over-a-parsed-command.md)

## Status

Proposed 2026-12-25 for register row P21, awaiting the owner's acceptance.
Exception to `spawn-owner` and `edge-names`.
Owner approval pending
Reviewer agreement pending

## Context

- Each shipped guard judged a raw line by regex: 8 fixes were a spelling the regex read otherwise than the shell does.
- 0230 named its reopen conditions: a guard past 100 lines or holding state across calls, and a JVM over 0.1 s.
  Measured 2026-12-25 on a laptop: one call takes 0.12 s (`-Xshare:auto -XX:TieredStopAtLevel=1`); four Bash guards cost four starts.

## Decision

- **A guard script under `scripts/guards` is a launcher**: `exec lib/run.sh <guard>`; the call's text on stdin, exit 2 blocks,
  any other outcome passes. Its wiring in `.claude/settings.json` stays tracked.
- **The Gradle module `guard` holds every guard**, `dev.jagt.orchestrator.guard`: `shell` reads the text once into statements
  (quotes, redirects, heredoc bodies, substitutions; `sh -c` and `eval` read in place), `write` reads what each program family
  writes, `tree` places a file and lists the tracked files, `check` holds one class per guard. It depends on no other module.
- **One `bash-call` event answers a Bash call in one JVM**: every Bash guard judges it, every refusal is reported, one per line,
  under 300 ms. Each guard keeps its own script for a call that needs it alone. `no-shell-write-to-tracked` joins them.
- **`GitTracked` alone starts `git`** (`ls-files`, `check-ignore`, `rev-parse --show-prefix`), **`Invocation` alone names `setsid`**: the module has
  no jagt port to spawn through and parses contributor shell, so its wrapper words list that program.
- **Fitness row `guard-uses-reader`** at 0: no line of a guard script matches a command with `grep`, `sed`, `awk`, `perl`, `tr` or `cut`.
- **`run.sh` runs `guard/build`**, this tree's or the main checkout's; unbuilt, it exits 1 naming `./gradlew -q :guard:classes`.
- A new module raises `gradle-modules` 12 to 13, `source-sets` 28 to 30 and `dependency-lines-in-build-gradle` 100 to 104;
  the `guards` log and archive requirements move verbatim to `archives` (0358), `spec-capabilities` 66 to 67.

| row | class | why it stays |
|-----|-------|--------------|
| `spawn-owner` | `ChildProcesses` | the owner that spawns and reaps every child |
| `spawn-owner` | `Git` | `build-logic`'s own process call, outside the application |
| `spawn-owner` | `GitTracked` | the guard module's git reads of what is tracked or ignored, outside the application |
| `edge-names` | `Invocation` | the guard module parses contributor shell by design: its wrapper words name `setsid` |

## Rejected

- A shell grammar library or a longer regex per guard: the next shape is the next bypass (0310).
- A JGit read of the index, or the launcher passing the file list: a library for one read, a list per call the shell builds.

## Reopen when

- A guard call passes 0.3 s on a contributor laptop, or a second class of `guard` needs a process.
