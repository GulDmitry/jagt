## Why

A copy's own `jagt.yml` named no Master choice, so the start refused it once `roles.master.mode` and `roles.master.mine` became required.

## What Changes

- A new requirement: the copy's `jagt.yml` sets `roles.master.mode: off` and an empty `roles.master.mine`, so the start check finds every required choice.
