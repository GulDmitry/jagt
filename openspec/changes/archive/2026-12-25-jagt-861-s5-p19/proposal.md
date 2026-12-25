## Why

A boardTest that opens its own page escapes the coverage count and the fake clock; one that shares a context with a live job
reads state a job wrote. 16 fixes of S5.1 were board defects a live job or an uncounted page hid.

## What Changes

- `BoardBrowser` and `BoardPageContext` own every page, context and clock move; row `boardtest-opens-via-fixture` counts a
  boardTest line that opens a page or a context, moves a clock or closes a page outside them.
- The board context schedules only the job a test ticks (`FakeBreakableJob.OnlyThisJob`); row `boardtest-no-live-job` counts a second
  Spring context, a second job catalog or a `runNow` of any other job in a boardTest; `BoardNoLiveJobTest` pins the catalog.
- A case needing a state a job used to write seeds it through `StateService` (the stop asked about, the question left unanswered, the plan left to the human).
