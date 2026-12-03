## Why

A task whose primary repository held only a session's untracked note owed a request there, so every sweep ended pending
and the other repository's threads went unanswered.

## What Changes

- Only a commit past the target or a changed tracked file makes a repository owe a request; an untracked file alone does not.
- A repository git cannot read makes the sweep unreadable, naming it and the cause, instead of pending forever.
