## Why

A plan the Master read and may not approve left its task silent for hours: no verdict was recorded, so the review re-entered every tick and nobody was told.

## What Changes

- A plan verdict that `mine` or a plan-mode task keeps is recorded as read and left to the human.
- A plan review that writes no verdict is asked once more, then left to the human.
- A question or plan that stays with the human is pinged again after an hour.

## Capabilities

### Modified Capabilities

- `master`: a plan left to the human is recorded; a review with no verdict is retried once.
- `notification-routing`: a wait on the human is pinged again.
