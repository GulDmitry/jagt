## Why

A task changed `Keeps`, a record only the state file reaches, and its `testsFor` lines named no test of the module: 25 core cases stayed red unseen.

## What Changes

- A changed main class of a module makes `testsFor` list that module's whole `test` task, in place of its `--tests` filters.
