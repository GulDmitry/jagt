# shelf-api — contract

Version: **3**, the value of `contract` at `GET /version` and of `CONTRACT_VERSION` in `shelf/__init__.py`.

A field or a path added raises the version; a client built on an older one keeps working. A field or a path renamed
or removed raises the version and breaks every client reading it: its clients change in the same piece of work.

Every `/api` path needs the header `X-Shelf-Token`. Bodies and answers are JSON.

| method and path | body | answer |
|-----------------|------|--------|
| `GET /health` | | `{status}` |
| `GET /version` | | `{service, contract}` |
| `GET /api/books?q=<prefix>` | | a list of `{id, title, isbn}` |
| `POST /api/books` | `{id, title, isbn}` | `{id, title, isbn}` |
| `GET /api/members/<member>/loans` | | a list of loans |
| `GET /api/members/<member>/notice` | | `{notice}`, a list of lines |
| `POST /api/loans` | `{member_id, book_id}` | a loan |
| `POST /api/loans/<loan>/renew` | | a loan |
| `POST /api/loans/<loan>/return` | | `{loan, fine_cents}` |
| `GET /api/reports/late` | | a list of member ids |

A loan is `{id, member_id, book_id, due_at, renewed}`; `due_at` is seconds since the epoch.

A refusal answers `{error}`: 401 without the token, 409 for a rule of [`SPEC.md`](SPEC.md), 400 for a bad body, 404 for an unknown path.

Known clients: `shelf-client`, which pins the version in its `contract.lock`.
