## Why

Acceptance ended unprovable at landing on a deploy whose green deploy job jagt itself had read: the brief withheld it (JAGT-948).

## What Changes

- The code host's pipeline half reads the green deploy job of a pipeline on a commit holding the deployed sha, child pipelines included.
- Acceptance's brief names that job, its pipeline and the later commit holding the sha, where the host names one.
