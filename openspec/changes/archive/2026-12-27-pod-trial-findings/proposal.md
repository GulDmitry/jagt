## Why

A server whose root holds no `i18n/` folder logged Spring's warning "Appended trailing slash to static resource location": `Path.toUri()` ends in a slash for an existing folder only.

## What Changes

- `FolderLocation.of` gives every served folder its trailing slash, the root's `i18n/` and `board.dir` included.
- Requirement `A folder the root lacks is served without a warning` of `board-app` states it.
