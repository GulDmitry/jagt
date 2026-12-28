## Why

Four `java -jar fake.jar --orchestrator.instance=t1` processes ran orphaned a day after their suite: a mutation run kills a test JVM, and the board a test started outlives it.

## What Changes

- `FakeBoard`, the one board the instance tests start, ends when the process that started it ends, killed or not.
- Requirement `A board a test starts ends with its starter` of `instances` states it; `CopyStartLifetimeTest` pins it.
