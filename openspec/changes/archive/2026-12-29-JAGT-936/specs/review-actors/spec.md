## MODIFIED Requirements

### Requirement: A draft is spent by a ship that posts it
`CodeReviewConfig.shipPostsEveryDraft` SHALL decide when drafts are spent: under `postReviewReplies=false` or a partial
`reviewReplyAuthors` filter none is. The announcement stands, whatever the status, until you post or end them.
Your-move SHALL say drafted replies wait, whatever the round reported, and name a ship as posting them only where a cell says so.
A ship's replies step SHALL name the notes the board posted, which the session never posts again.

#### Scenario: Drafts a ship left
- **WHEN** you `ship` under `postReviewReplies=false`, or a ship leaves drafts to a person's note unposted and the task leaves the hand-back
- **THEN** the announcement stands: the card still shows them pending

#### Scenario: No code changed
- **WHEN** a round reports `NO_CHANGES` and drafted replies wait
- **THEN** the your-move notification says drafted replies wait, and a ship posts them only where a cell says so

#### Scenario: A ship after the board posted
- **WHEN** the board posted ABC-42's block for note 21 and the file also holds one for note 22, and you `ship`
- **THEN** the ship step names note 21 as already posted, and each thread holds one reply

### Requirement: A human posts the drafts they pick
A human MAY post the person's and bot's blocks they pick in the Drafted review tab, whatever RPU, RRA and the verdict.
Each block's box text SHALL be posted into its own thread under the acting account.
An untouched reply opens with the AI line where PRR is `true`; a rewritten one is posted exactly as typed.
A posted block is spent. Nothing is resolved, no code is pushed, and `review_replies.md` stays the session's.
A posted block SHALL be refused, and one task runs one post at once.
#### Scenario: P8 The human posts picked blocks
- **WHEN** the human picks two of three postable blocks in ABC-42's Drafted review tab and presses Post selected
- **THEN** each box's text is posted into its own thread, and the third block stays pending
- **AND** a FIXED block is postable whatever was pushed
- **AND** `review_replies.md` is unchanged, and the next round treats a posted thread as H1
#### Scenario: P9 The host refuses a pick
- **WHEN** the host refuses one picked post
- **THEN** the tab names that block and the cause, the block stays pending with its edit, and the others are posted
#### Scenario: A second press while a post is in flight
- **WHEN** the human presses Post selected again while ABC-42's first post still runs, or after its block was posted
- **THEN** the second press posts nothing and says why, and the button stays disabled until the first answers
