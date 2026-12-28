## Why

The card's Code and Diff buttons and the Code and Diff tabs answered one question twice: show me the code, show me the change.

## What Changes

- The card loses its Code and Diff buttons; `TaskAction.CODE` and `DIFF` leave the card's groups for a group no card draws and lose their keys.
- `o` selects the Code tab and `g` the Diff tab of the open task; the key hint names both.
- The typed `code` verb stays, and still selects the Code tab.
- Not in this change: the open-in-editor verb in the Code tab's header, which waits on the code verb's editor gate.

## Capabilities

### Modified Capabilities

- `board-workspace`: the keys requirement adds `o` and `g`; the tabs requirement says the card draws no Code or Diff button.
- `board-verbs`: the editor verb is no longer pressed on a card.

### New Capabilities

None.
