## Why

A task stopped as `SILENT` six times in 14 days after the same instruction went to a fresh session 8 to 18 times a day. The silent chain asks the
session for a report; the session reports the status it already stands at and ends its turn; that report started the chain afresh, so its cap never
held. At `VERIFYING` the chain also ran while jagt ran the verification, and each relay it sent dropped the verification's next step.

## What Changes

- A report leaving the status where it stood, or a working read, counts the turn's deadline again and keeps the attempts spent; only a status that
  moves or a stop that ends starts the chain afresh.
- A task at `VERIFYING` holds no session turn: its wait is the verification row's.
- The `silent` step and the unreported turn-end refusal ask for `IN_PROGRESS` together with the next step in the same turn, never a report alone.
