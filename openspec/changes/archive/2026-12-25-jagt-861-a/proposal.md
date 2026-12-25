## Why

A pre-release review found six holes in starts and memory: several starts in one tick all passed a gate that reads instant use; a start held for memory ran only while some task existed;
one that was refused or threw at its late run vanished; a restart left a card saying "waits for memory" for ever; the cgroup use counted reclaimable page cache; an unreadable
record was written over; an idle end reaped one repository's worktree of a multi-repository task.

## What Changes

- A start the gate let pass counts as one session of memory used for two minutes; the cgroup use leaves out inactive page cache.
- A start held for memory runs from its own job (`held-starts`), and stays as an interrupted start naming why when its late run is refused or throws.
- The first read of a task after a restart starts the session its stored memory wait held back.
- A record that cannot be read is never written over; a start that needs the write is refused.
- An idle end reaps every repository's worktree of the task.
