## Why

After a check, the card shows only the word `accepted`: not a check that found a row not met, asked or failed, nor the sha and environment it read.

## What Changes

- Each enabled model role's last result on the deploy tip shows on the card as one chip, `<glyph> <role>`: ✓ passed, ✗ not met, ? asks, ! failed.
- The chip replaces the `accepted` status word: a passed check no longer rewrites the card's status.
- A check's record keeps the environment url, shown in the chip's hover with the sha and the age.
