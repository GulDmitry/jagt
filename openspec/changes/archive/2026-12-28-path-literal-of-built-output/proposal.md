## Why

`RepositoryPathLiteralsTest` failed on `../build/libs/jagt-run.jar`, a file `stageJar` writes: it exists only where the jar was staged, so the test was red on a clean checkout and in CI.

## What Changes

- A `../` path literal naming a generated `build/` output is not judged: the file is the build's, not the repository's.
