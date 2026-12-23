## Why

The installed board shows its waiting count only inside its window, and a desktop banner pings once, so the human cannot see without opening the window that tasks wait on them.

## What Changes

- The installed board sets its app icon badge to the header's waiting count, from the same render, and clears it at 0 and while the backend is unreachable.
- A browser without the Badging API gets the board as before.
- The legend row of the waiting count says the app icon shows the same number; the board gets no new mark.
- The lost-reach requirement joins two of its split WHEN/THEN pairs, so the board spec stays at its 200-line budget; no fact changes.
