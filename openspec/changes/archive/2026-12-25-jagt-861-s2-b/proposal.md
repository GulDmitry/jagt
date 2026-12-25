## Why

A pre-release review found five defects whose behaviour no spec pinned:

- a ship by jagt overwrote a reviewer's commit, or a branch the host protects, under a bare lease;
- a protected-path stop came back every round for the same change;
- an open removal request let its class be proposed again;
- one malformed record line made the whole refine source unreadable every run;
- two relays could lose one write to the task's context file.

## What Changes

- The lease of a ship by jagt names the tip jagt pushed last, and only a non-fast-forward refusal repeats the push.
- A hand-back showing the change a task last stopped on, path and tree alike, owes no second stop.
- A class whose newest event is a removal is not proposed again.
- A malformed record line is skipped and counted; the source's other lines are read.
- The context file is read and written under one hold of its lock.
