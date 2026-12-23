## Why

No check linked a spec scenario to the test that pins it, and the batch reviewer read the author's commit bodies.

## What Changes

- A scenario has an ID, `<capability>/<slug of its title>`; a test names the scenario it pins by a marker (decision 0321).
- Fitness rows fail a marker naming no scenario and hold the count of unpinned scenarios as a ratchet.
- `testsFor` runs every test naming a scenario of a change delta.
- The batch reviewer reads commit subjects and the diff, never a body.
- Two requirements move out of `spec-changes` to `principles`, which holds their topic, to keep the page under 200 lines.
