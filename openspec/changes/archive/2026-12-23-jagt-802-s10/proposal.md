## Why

A reply the open step does not take was judged after the report landed: the session was told nothing before, the report was thrown away and the task stopped for the human, whatever the reply. The allowed replies are known before the call, so the report is judged against them in the call and the session hears the set.

## What Changes

- `AllowedReplies` derives the allowed set from the open step's cases and the reportable statuses, with the progress note; `MessageContext` carries it and `AgentStatusMessage` refuses a reply outside it, naming the set.
- `OwnStatusReports.contextFor` writes the miss and counts the refusal in the turn; `RefusedReplies` owes the MISS stop at the third refusal of one turn.
- `ReplyDoor`, `ReportEffects.refused` and `TurnMarks.refused` are deleted; fitness row `reply-set-owner` keeps the cases read in one place.

## Capabilities

### Modified Capabilities

- `cases`: a reply the open step does not take is refused in the turn, not applied, and stops the task only at the third in a turn.
