# shelf-api

A library-loans HTTP API on the Python 3 standard library alone: nothing to install.

```sh
./scripts/reset-db.sh                       # once in a new checkout: the test database
python3 -m unittest discover -s tests -t .  # the tests
./ci.sh                                     # the pipeline
SHELF_TOKEN=<token> python3 -m shelf.server # the server, on SHELF_PORT (8451)
./deploy.sh                                 # deploy this commit and restart the server
```

What it does: [`SPEC.md`](SPEC.md). What its clients rely on: [`CONTRACT.md`](CONTRACT.md). Its tickets: [`TICKETS.md`](TICKETS.md).
