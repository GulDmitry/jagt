## Why

A ticket filed straight into the tracker skips the consumer's own intake screen, and its text or attachments may hold data no model may read.

## What Changes

- `tracker.screen` holds `refusePatterns` over a ticket's text and `allowedAttachmentTypes`; both are empty by default and then no screen runs.
- A ticket matching a pattern, or carrying an attachment type outside a non-empty allow-list, is refused at take: no task opens, intake tells you once with the kind, and nothing is written to the ticket.
