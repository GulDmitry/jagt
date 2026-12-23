## Why

A class fixed in many defect families does many jobs; the fix count of `hotSpots` cannot tell it from a class fixed often in one family.

## What Changes

- `hotSpotFamilies` writes the defect families of the main class the fix commits of the last 30 days span the most of.
- The row `families-per-class` of `fitness.yml` counts them against a ceiling that only falls ([0302](../../../docs/decisions/0302-a-class-fixed-in-many-families-is-a-wide-state-holder-and-splits.md)).

## Capabilities

### New Capabilities

### Modified Capabilities

- `engineering`: a class fixed in too many families fails the build.
