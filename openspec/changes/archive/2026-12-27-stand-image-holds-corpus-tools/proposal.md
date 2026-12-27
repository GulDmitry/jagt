## Why
The stand image lacked python3, so the corpus project's setup command failed on the server track.

## What Changes
- `base/Dockerfile.stand` installs python3.
- A test checks every setup script's interpreters against the base recipes.
