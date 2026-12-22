## Why

`stageJar` points the `jagt-run.jar` link at a new timestamped file; watching the link's target follows the retarget and reports the running jar as corrupt though the JVM's resolved file is untouched.

## What Changes

- `RunningJarWatch` resolves the jar at startup and watches that real file.
- A link retargeted to a newer staged build logs INFO `newer build staged` and sends the restart banner saying a newer build is staged.
- A rewritten or removed resolved file still logs ERROR `running jar rewritten` with `class loading corrupt`.

## Capabilities

### Modified Capabilities

- `supervisor`: a retargeted staged jar link is a newer build, not a corrupt running jar.
