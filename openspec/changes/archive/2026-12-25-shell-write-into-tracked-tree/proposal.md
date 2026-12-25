## Why

`no-shell-write-to-tracked` judged a write target by `git ls-files` alone, so a shell or Python write that creates a new
file in a tracked folder (a new test class) passed and skipped the read-first guard. Python writes slipped too: `mode='w'`,
`r+`, `Path.open('w')`, `os.path.join` and `Path / name` targets, `shutil` and `os.rename`, a path in `sys.argv`,
`python3.12`. A write after `cd` resolved against the wrong folder.

## What Changes

- A write target counts when git tracks it, or when it is new in a folder below the repository root that holds a tracked file
  at any depth, unless git ignores it. A path outside the repository, a folder with no tracked file and the root pass.
- `GitTracked` answers the git questions; `TrackedTarget` judges the target. One gate for every path to the harm.
- Python writes read the spellings above; a `cd` folder prefixes the relative targets after it.
- Known to pass: a Python write by a variable or built path the source does not spell as literals.
