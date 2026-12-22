# shelf-api — rules

- `SPEC.md` is the source of truth; a change of behaviour changes its row, its code and its test together.
- `CONTRACT.md` is what clients read; a change there raises the version and names the clients it breaks.
- Python 3 standard library only: no dependency, no install step.
- Every requirement has a test in `tests/`; a fixed bug gets a test that fails without the fix.
- `./ci.sh` is the pipeline and must be green before a hand-back; it is never weakened to pass.
- Money is integer cents (R9).
