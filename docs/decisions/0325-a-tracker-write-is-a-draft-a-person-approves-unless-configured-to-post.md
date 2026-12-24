# 0325 — A tracker write is a draft a person approves, unless configured to post

[← decisions](README.md) · on [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted with the commit landing S1 of its task.

## Context

- Tracker access was read only: `TrackerWorkflow` judges stages, the assistant reads, jagt holds no credential.
- A delivery pipeline needs the ticket moved on take and commented with the request link.
- Some organisations require a person to read every tracker post.

## Decision

- **A write is configured per event**: `tracker.events.<event>` holds `transition`, `comment`, `mode`; no event is set by default.
- **`draft` is the default mode**: the text is kept on the task and the board offers `approve`; the approve writes it once.
- **An unasked tracker write exists only in `post` mode**, which the install turns on per event by name.
- **The write goes through the assistant that reads**, so jagt holds no tracker credential.
- **Each event is written once per task**: the record on the task, drafted or posted, is the gate.

## Rejected

- Posting by default: an install that never read the key would write to its tracker.
- A reject verb: an unwanted draft stays unapproved, and the event config is the place to switch it off.

## Reopen when

- An organisation needs a third mode, such as an approval by someone other than the task's owner.
