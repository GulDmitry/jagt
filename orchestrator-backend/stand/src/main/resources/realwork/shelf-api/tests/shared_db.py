"""The SQLite file the integration test runs on; `python3 -m tests.shared_db` resets it."""

import os
import tempfile

from shelf import store

PATH = os.environ.get("SHELF_TEST_DB", os.path.join(tempfile.gettempdir(), "shelf-api-test.db"))

if __name__ == "__main__":
    store.reset(PATH).close()
