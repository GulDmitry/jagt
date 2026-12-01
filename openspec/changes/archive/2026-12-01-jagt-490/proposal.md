## Why
A task holding several requests read its joined request list as one address, so every thread's author kind was unknown.

## What Changes
- Each request is read for its own notes; a thread takes the kind from the request its link names.

## Impact
- `review-actors`: scenario P7.
