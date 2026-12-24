## ADDED Requirements
### Requirement: A human posts the drafts they pick
A human MAY post the person's and bot's blocks they pick in the Drafted review tab, whatever RPU, RRA and the verdict.
Each block's box text SHALL be posted into its own thread under the acting account.
An untouched reply opens with the AI line where PRR is `true`; a rewritten one is posted exactly as typed.
A posted block is spent. Nothing is resolved, no code is pushed, and `review_replies.md` stays the session's.
#### Scenario: P8 The human posts picked blocks
- **WHEN** the human picks two of three postable blocks in ABC-42's Drafted review tab and presses Post selected
- **THEN** each box's text is posted into its own thread, and the third block stays pending
- **AND** a FIXED block is postable whatever was pushed
- **AND** `review_replies.md` is unchanged, and the next round treats a posted thread as H1
#### Scenario: P9 The host refuses a pick
- **WHEN** the host refuses one picked post
- **THEN** the tab names that block and the cause, the block stays pending with its edit, and the others are posted
