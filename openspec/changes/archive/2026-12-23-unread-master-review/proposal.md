## Why

A Master review that read nothing was turned into a question to the human and relayed through the session. The session left `PLAN_PENDING`, was told it carried a question it never asked, and the plan approval vanished from the card: nobody held a move.

## What Changes

- A round no role could read is an unread verdict, never a question; the session is told nothing and keeps its status.
- A plan stays `PLAN_PENDING` with `approve-plan` the human's.
