## Why

The domain refactor of JAGT-959 needs each package of jagt on one named home. `fitness.yml` had no key to declare it, so no row could check it.

## What Changes

- `project.contexts` of `fitness.yml` maps each home's name to its kind, package patterns and capabilities.
- The fitness library reads and validates the key and names no project.
