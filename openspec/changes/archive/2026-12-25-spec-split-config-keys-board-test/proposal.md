## Why

`startup` (231 lines) and `engineering` (234) pass the 200-line page budget.

## What Changes

- `startup` hands its two `jagt.yml` key requirements to the new capability `config-keys`.
- `engineering` hands `A board test runs no live job` to the new capability `board-test`.
- `engineering` also hands its four test-gate requirements to the new capability `test-gates`, since the board-test move alone left it at 226 lines.
- Requirements and scenarios move verbatim, but for the first `config-keys` requirement, reworded to sentences of 25 words or fewer.
- The scenario markers in four test files name the new capabilities.
- `session-host` splits one 27-word sentence, red on `release`.
- `spec-capabilities` rises 63 to 66 (decision 0358).
