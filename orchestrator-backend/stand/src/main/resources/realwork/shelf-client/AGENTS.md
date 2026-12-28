# shelf-client — rules

- `SPEC.md` is the source of truth; a change of behaviour changes its row, its code and its test together.
- The client reads only what `shelf-api`'s `CONTRACT.md` names; `contract.lock` is the version it was built on.
- A field the client starts to read raises `contract.lock` to the version that added it.
- Python 3 standard library only: no dependency, no install step.
- `./ci.sh` is the pipeline and must be green before a hand-back; it is never weakened to pass.
