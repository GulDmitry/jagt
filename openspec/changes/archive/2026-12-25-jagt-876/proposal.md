## Why

The server image the stand built had no herdr: its pinned base image predates the herdr install in `base/Dockerfile`, and startup refused.

## What Changes

- The image suite (`container-suite.sh`) builds the image and refuses, before starting it, when `herdr` or `tmux` is not on its PATH.

## Capabilities

### Modified Capabilities

- `server-environment`: one scenario, the pinned base holds herdr and tmux on PATH.

## Impact

`orchestrator-backend/scripts/container-suite.sh`, `ImageConfigFileTest`.
