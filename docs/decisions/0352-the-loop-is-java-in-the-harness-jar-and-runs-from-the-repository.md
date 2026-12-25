# 0352 — The loop is Java in the harness jar and runs from the repository

[← decisions](README.md) · rule: [`AGENTS.md`](../../AGENTS.md) "Code" ·
on [0227](0227-a-script-with-logic-is-java.md), [0180](0180-each-spheres-industry-standard-is-jagts-floor.md),
[0230](0230-contributor-guards-are-tracked-shell-the-loop-the-backlog-and-the-owners-limits-stay-private.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-25, decided by the owner.

## Context

- The loop's control flow is a shell script of 427 lines: sessions, restart, signal traps, jar snapshot.
- Its defects are the shell's own: `set -e` deaths, status 0 after a death by signal (bash 3.2), `BASH_COMMAND` as a failure's name,
  a relative `$0`, bash reading a script that an install replaced; each got one more trap, and no check of the build reaches it (0227).
- The loop runs from copies in the home folder, and a second project needs it with its own root, state, budget and prompt.

## Decision

- **The loop is Java in the harness jar**, package `harness.loop.run`: ports for processes, time and the terminal (the clock is built once, in `LoopPorts`), fakes in the tests.
  It calls the verdict classes directly, never through a subprocess.
- **A launcher in the repository execs a per-loop snapshot of the built jar**: a build never changes a running loop; nothing is copied home.
- **One loop serves several projects by a profile**, a properties file; relative paths are relative to `root`, which is relative
  to the profile's folder. Keys: `root`, `state` (default: a git-ignored folder in the project), `budget` (a command that exits
  with the budget codes, a script or a jar verb; `{jar}` is the snapshot), `cli` (the agent CLI's driver, `claude` today),
  `prompt` (the files holding the prompt sections), `scripts` (the files whose jar verbs the snapshot must serve; a missing verb
  refuses the start); optional commands `watchdog` (run beside the sessions), `gate` (run at the end on commits not yet gated), `stop`, `close` (closes a Done task).
- **The profile is two files**: a tracked base holding no machine path (a test pins it) and a git-ignored overlay beside it,
  `<name>.local.properties`, for machine values. The overlay's keys override the base's; the loader reads both.
  The launcher takes `--profile <file>` for another project's profile; this project's profile is the default.
- **An outer `supervise` process restarts the inner loop**, a child JVM, on every end without its clean-end marker, `kill -9` included:
  at most 3 times in 60 minutes, each start, exit and restart on a `loop.log` line. The clean ends are the budget's stop, `--done`
  and the owner's interrupt (exit 130). A restart keeps the spawned agents, builds and daemons running; past the limit, or at a clean end,
  the full stop follows.
- **No project leaks into the home folder**: every script, launcher and state folder lives in the project's repository, outside its
  public git; nothing goes to the home bin or a home dot-folder. The other scripts and the state folder move in a later step;
  until then the running loop keeps its paths.
- **What it replaces**: the session loop, `stop_all`, `restart`, the traps and the snapshot of the installed script.

## Rejected

- A fix per defect in the script: the next trap breaks the one before, and no gate sees it.
- A supervisor in shell: the same signal defects; one loop per project: the loops drift.
- A restart by `exec` inside one JVM: `kill -9` ends the JVM that would restart itself.

## Reopen when

- The supervisor itself is killed twice in a month and nothing restarts it.
- The restart limit is reached more than once a week: a restart hides a defect that wants its own stop.
