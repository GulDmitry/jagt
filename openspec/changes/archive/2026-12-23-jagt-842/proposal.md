## Why

A session's `<hard_safety>` names git writes only. A ticket can make a session ask for a credential's value, expose the environment
or send project data to a host the project does not call.

## What Changes

- `<hard_safety>` gains three rules: a credential is named by its variable, never asked, printed or committed; a change exposing a secret
  or the environment is a question before any code; project data goes to no host the project does not already call.
- The Master brief holds the same for a diff: `secret in diff` also covers an exposed secret or environment, and `data to a new host` is new.
- Three scenarios of "The brief is a file you may copy" and others sit in fewer lines; their meaning stays.
