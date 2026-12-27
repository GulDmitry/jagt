## Why

The restart case killed jagt's JVM under the server starter's `onStop: end` and expected the old screen to survive; `shutdown` says `end` records sessions gone and closes windows.

## What Changes

- The JVM-kill case runs with `onStop: keep` and expects the screen kept.
- Scenario `The JVM is killed` of `stand-engines` names `onStop: keep`.
- `onStop: end` stays as `shutdown` states it; the SIGTERM case already pins it.
