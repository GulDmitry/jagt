## Why
A live real-work run only waited for a `finish` file and never acted as the human, so a session that asked waited for ever, and its 12 h limit threw with no record.

## What Changes
- A live run's human approves plans, deploys and answers each question once, from the case's `human` line.
- A live run ends on `finish`, on every task finished or on a 40-minute wall limit (`-Plimit`), and its record names which.
