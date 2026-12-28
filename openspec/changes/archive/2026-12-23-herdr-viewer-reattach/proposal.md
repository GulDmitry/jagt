## Why

The viewer check read the terminal's own command line as a live herdr client, so a kitty window left with a bare shell after `herdr session attach` exited was never reopened.

## What Changes

- A client of the session is a process whose own executable is herdr and whose arguments are `session attach <session>`; a terminal holding that command as an argument is not one.
