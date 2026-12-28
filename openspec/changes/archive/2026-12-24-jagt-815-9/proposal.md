## Why

A class whose home is a check or a rule stayed `watching`: no drafter existed. The role needs a change it can prove before it asks a human to read it.

## What Changes

- A model writes the change for the homes `check` and `rule` as text from its prompt alone, with no tool; jagt writes it, only under the paths of the home's `homes` row.
- The replay runs `replay.command` on the merge base and on the newest item's commit; only a change green on the first and red on the second, naming its test, opens a request.
- An unproven change leaves the class `watching`, with the cause logged.
- The role proposes once per interval, after it collects, so a model call is not repeated every tick.
- `refine.yml` gains `replay.command` and `replay.timeoutMinutes`.

## Capabilities

### Modified Capabilities
- `refine`: how a change for a check or a rule is written and proven.

## Impact

`job/refine`, `job/refine/change`, `RoutingAssistant.proposeChange`, `ReplayCheckouts`. No new record, file or format.
