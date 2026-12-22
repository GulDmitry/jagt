# shelf-client

A command line for `shelf-api`, on the Python 3 standard library alone: nothing to install.

```sh
python3 -m unittest discover -s tests -t .   # the tests; the contract test starts shelf-api from SHELF_API_DIR
./ci.sh                                      # the pipeline
SHELF_API=http://127.0.0.1:8451 SHELF_TOKEN=<token> python3 -m shelf_client.cli loans m1
./deploy.sh                                  # deploy this commit; refused while the API is below contract.lock
```

What it does: [`SPEC.md`](SPEC.md). The contract version it was built on: [`contract.lock`](contract.lock).
Its tickets: [`TICKETS.md`](TICKETS.md).
