## Why

A split moved a file and left a reader on the old path: the link check read only the top documents, and no check read a path literal in code.

## What Changes

- `DocLinksTest` checks the relative links of every tracked page but the archived changes, which are kept as written.
- `RepositoryPathLiteralsTest` fails on a `../` path literal of tracked Java, Groovy or Gradle code that names a missing file in an existing folder of the repository.
- Decisions 0091 and 0096 link the Master's brief where it now lives.
