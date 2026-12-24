## Why

On the open task, the question sits in the card and the message line at the pane's foot, under the history, so the human scrolls to answer and types the options by hand.

## What Changes

- While the open task needs input, the one message line stands directly under the question and holds the focus when the task opens; the foot holds none.
- Each option the session wrote in `task_notes.md` (`option: <answer> — <cost>`, the pick on `pick:`) is a chip under the question, the pick marked; a chip fills the line and never sends it.
- A full commit sha in the question shows its first nine characters, its hover the whole.
- `TaskView` carries `asking`, `options` and `pick`; the board draws no second control.

## Capabilities

### Modified Capabilities

- `board-workspace`: the message line's place and its chips while the task needs input.
