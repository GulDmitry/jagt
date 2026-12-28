## Why

A `password` mode with a value that is no bcrypt hash was refused without the command that makes one.

## What Changes

- The refusal names `htpasswd -nBC 10 "" | cut -d: -f2`.
