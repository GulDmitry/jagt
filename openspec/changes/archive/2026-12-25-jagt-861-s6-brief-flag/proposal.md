## Why

A human's edit of a role brief leaves the shipped evals proving a text nobody runs, and nothing on the board says so.

## What Changes

- Each read of the board's state compares every `roles/<id>/brief.md` with its shipped `brief.md.dist`.
- A difference shows one plain mark in the head, naming each file and saying no shipped eval covers it.
- The mark ends on the read that finds the files equal; it stops no card and refuses no job.
