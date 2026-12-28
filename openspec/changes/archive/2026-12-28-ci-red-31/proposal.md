## Why

The repeat-edit case asserted 300 ms, JVM start included; a loaded CI runner starts the JVM slower and the case went red on a tree whose guard read nothing twice.

## What Changes

- The repeat edit under a 500 MB log is held to a hang guard of 2 s, below a full scan of that log (4 s measured) and above a cold JVM start.
