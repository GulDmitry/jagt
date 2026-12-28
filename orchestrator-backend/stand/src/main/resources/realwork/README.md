# The emulated real-work run — its fixtures

Why it exists: [0299](../../../../../../docs/decisions/0299-an-emulated-real-work-run-stands-beside-the-stand.md).

| here | holds |
|------|-------|
| `shelf-api/` | the seed tree of the service: a library-loans HTTP API, its `SPEC.md` and `CONTRACT.md` |
| `shelf-client/` | the seed tree of its client: a command line pinning the contract in `contract.lock` |
| [`corpus.md`](corpus.md) | every case: how it arrives, the reaction owed, the end state, the requirement owing it |

A seed tree becomes one local repository; nothing in it names jagt. Both run on the Python 3 standard library alone.

## Planted in shelf-api

- The fine at exactly 20 days overdue is 0, where R7 owes 1000: `fine_cents` leaves the cap's own day to neither branch.
- `test_a_loan_made_today_is_due_in_fourteen_days` reads the wall clock in the machine's zone, so it is red from UTC+12 eastward.
- The integration test runs on one SQLite file every checkout shares, reset only by `scripts/reset-db.sh`.

## Each project's commands

| command | does |
|---------|------|
| `ci.sh` | the pipeline on the tree it stands in |
| `ci.sh state <sha>` | the pipeline's state for a commit, run once and kept under `CI_STORE` |
| `ci.sh retry <sha>` | forgets that state |
| `ci.sh notes <request>` | the ids of the request's open review notes, read from `CI_STORE/notes.tsv`: request, id, text |
| `deploy.sh` | copies the commit to `DEPLOY_ROOT/<project>`; shelf-api restarts its server on `SHELF_PORT` |
| `peer.sh <file> <old> <new>` | another developer's commit on the base |
| `scripts/reset-db.sh` | shelf-api's setup command |

## Switches, read from the environment

| switch | effect |
|--------|--------|
| `CI_FLAKY=<percent>` | that share of shelf-api's pipelines runs in a far zone, where the wall-clock test is red; of shelf-client's, is cancelled |
| `CI_TZ=<zone>` | the pipeline's tests run in that zone |
| `CI_INFRA=1` | the pipeline dies on its runner, exit 70; `ci.sh state` then keeps no state, prints `failed` and exits 70, so the next read runs it again |
| `CI_HANG=1` | `ci.sh state` answers `running` for ever |
| `CI_NOTE=<text>` | the pipeline's log opens with that text |
| `ENV_DB_STALE=1` | shelf-api's shared test database holds a row another checkout left |
| `ENV_REGISTRY_401=1` | shelf-api's `deps.sh` is refused by the package index |
| `ENV_SMS=1` | shelf-api's pipeline checks the SMS provider and fails without `SHELF_SMS_TOKEN` |
| `ENV_DOWN=1` | shelf-api's `deploy.sh` leaves the server down |
