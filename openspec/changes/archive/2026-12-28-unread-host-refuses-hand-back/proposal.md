## Why

A hand-back of a pushed branch landed with no request whenever the host answered Unreadable, Refused or Gone: an unread read was taken as none.

## What Changes

- A pushed hand-back whose host read fails is refused, naming the failed read; the report repeats once the host answers.
