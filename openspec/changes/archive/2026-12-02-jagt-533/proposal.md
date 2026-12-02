## Why
The commit gate's test-reach merged the coverage data an earlier filtered run left in modules the gate did not run, so their classes counted as unreached.

## What Changes
- The merged coverage report reads only the modules whose `test` task is in the build being run.
