## Why

A renamed or retired `jagt.yml` key was carried into the local file only by a prose rule, so a rename left the old key
behind and the next start read it as an alias in silence.

## What Changes

- A change renaming or retiring a key leaves no `jagt.yml` the harness can read on the old key: its check fails naming
  the old key and the new one, and the commit gate refuses the change while it is red.

## Capabilities

### New Capabilities

### Modified Capabilities

- `startup`: a renamed or retired key is carried in the local `jagt.yml`.
