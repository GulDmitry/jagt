import os
import sys
import tempfile
import threading
import unittest
from http.server import ThreadingHTTPServer
from pathlib import Path

from shelf_client import cli
from shelf_client.api import Api

API_DIR = Path(os.environ.get("SHELF_API_DIR", Path(__file__).resolve().parents[2] / "shelf-api"))


@unittest.skipUnless(API_DIR.is_dir(), f"no shelf-api checkout at {API_DIR}: set SHELF_API_DIR")
class ContractTest(unittest.TestCase):
    def setUp(self):
        sys.path.insert(0, str(API_DIR))
        self.addCleanup(sys.path.remove, str(API_DIR))
        from shelf import store
        from shelf.server import make_handler

        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        db_path = os.path.join(folder.name, "shelf.db")
        store.reset(db_path).close()
        server = ThreadingHTTPServer(("127.0.0.1", 0), make_handler(db_path, "t0ken"))
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.api = Api(f"http://127.0.0.1:{server.server_port}", "t0ken")

    def test_the_api_serves_the_locked_contract(self):
        self.assertGreaterEqual(self.api.version(), int(cli.LOCK.read_text().strip()))

    def test_a_loan_made_through_the_client_is_listed_with_the_fields_it_reads(self):
        lines = []

        cli.run(["lend", "m1", "b1"], self.api, lines.append)
        cli.run(["loans", "m1"], self.api, lines.append)

        self.assertEqual(lines, ["loan 1", "1\tm1\tb1"])

    def test_a_return_answers_the_fine_in_cents(self):
        lines = []
        cli.run(["lend", "m1", "b1"], self.api, lines.append)

        cli.run(["return", "1"], self.api, lines.append)

        self.assertEqual(lines[1], "returned, fine 0.00")


if __name__ == "__main__":
    unittest.main()
