## Why

No code raises a `design` or a `missing-check` stop, so the scenario "A design stop is routed to its role" can never occur.
A stop reason with no writer promises a notification nobody receives.

## What Changes

- The stop reasons are `not-reproducible`, `budget`, `protected-path`, `loop` and `infra`; `design` and `missing-check` go, with their triggers, built-in points and style-book cards.
- The routing scenario uses a `budget` stop.
- The stack-order rule of `acceptance-probes` is the `containers` driver's: with `containers: none` no order is checked.
