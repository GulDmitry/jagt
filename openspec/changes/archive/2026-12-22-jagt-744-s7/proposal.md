## Why

GitHub's review threads are read 100 at a time without paging, so a request past 100 threads undercounts its open ones. GitLab stops at 50 pages without saying so.

## What Changes

- GitHub's review threads are read page by page through their cursor, up to 50 pages.
- Where either host reaches 50 pages with more left, jagt logs a WARN that the thread count is a floor.

## Capabilities

### Modified Capabilities

- `debug-reads`: a new requirement holds the paging of a request's threads.

### New Capabilities

None.
