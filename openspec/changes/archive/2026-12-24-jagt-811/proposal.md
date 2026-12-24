## Why

A reviewer reads behaviour, decisions with the rejected option, risks, evidence and what is not done. Today a hand-back
carries one free line, so a project's request description holds whatever the session chose to write.

## What Changes

- `projects.<p>.reportTemplate` names the sections a hand-back report carries; empty keeps today's report.
- `update_agent_status` takes `reportSections`, a map of section name to text; a REVIEW_PENDING report missing a named
  section, or giving one empty, is refused as `validation` naming it.
- The ship instruction tells the session to write those sections into the request description in the template's order,
  then one line with the Master's verdict. `RequestDraft` stays: the request jagt opens itself is a later task's.

## Capabilities

### Modified Capabilities

- `protocol`: a hand-back carries the sections of a configured report template.
