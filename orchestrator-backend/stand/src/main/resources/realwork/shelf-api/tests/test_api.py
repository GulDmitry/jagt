import json
import os
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer

from shelf import store
from shelf.server import make_handler


class ApiTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        db_path = os.path.join(folder.name, "shelf.db")
        store.reset(db_path).close()
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), make_handler(db_path, "t0ken"))
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.base = f"http://127.0.0.1:{self.server.server_port}"

    def get(self, path, token=None):
        headers = {"X-Shelf-Token": token} if token else {}
        with urllib.request.urlopen(urllib.request.Request(self.base + path, headers=headers)) as answer:
            return json.load(answer)

    def test_an_api_path_without_the_token_is_refused(self):
        with self.assertRaises(urllib.error.HTTPError) as refused:
            self.get("/api/books?q=Du")

        self.assertEqual(refused.exception.code, 401)

    def test_an_api_path_with_the_token_answers(self):
        books = self.get("/api/books?q=Em", token="t0ken")

        self.assertEqual([book["id"] for book in books], ["b3"])

    def test_health_and_version_need_no_token(self):
        self.assertEqual(self.get("/health"), {"status": "ok"})
        self.assertEqual(self.get("/version"), {"service": "shelf-api", "contract": 3})


if __name__ == "__main__":
    unittest.main()
