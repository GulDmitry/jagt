## Why

A ratchet row counts its items, so a change that removes one finding and adds another passes: the cycle groups of `package-cycles` changed in 14 of 49 sampled commits at an unchanged count.

## What Changes

- A counted `max` row with `baseline: true` keeps its item keys in `fitness-baselines/<id>.txt` and fails on an item the file lacks and on a listed item no longer measured.
- `package-cycles`, `class-cycles` and every other counted row whose items are names carry a baseline; rows keyed by line or by source text stay count-only.

## Capabilities

### Modified Capabilities

- `fitness`: a baselined row fails on a swapped item at an equal count.
- `engineering`: a cycle swapped at the same count fails `package-cycles` or `class-cycles`.
