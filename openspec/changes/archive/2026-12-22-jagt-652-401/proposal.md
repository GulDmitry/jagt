## Why

The scenario says a registry 401 or 403 lists the check unverified only after two reads of an unchanged tree.
The code lists it on the first read: a rejected credential says nothing about the tree, so a second read cannot change it.

## What Changes

- The scenario drops "twice on an unchanged tree"; a registry-fetch line saying 401 or 403 lists the check unverified at once.

## Capabilities

### Modified Capabilities

- `attention`: the registry-rejection scenario matches the code.
