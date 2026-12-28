import json
import os
from datetime import date
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

from shelf import CONTRACT_VERSION, loans, store

TOKEN_HEADER = "X-Shelf-Token"
NOT_FOUND = (404, {"error": "not found"})


def route(db, method, parts, query, body):
    today = date.today()
    match (method, parts):
        case ("GET", ["books"]):
            return 200, loans.search(db, query.get("q", [""])[0])
        case ("POST", ["books"]):
            return 201, loans.add_book(db, body["id"], body["title"], body["isbn"])
        case ("GET", ["members", member_id, "loans"]):
            return 200, loans.loans_of(db, member_id)
        case ("GET", ["members", member_id, "notice"]):
            return 200, {"notice": loans.notice(db, member_id, today)}
        case ("POST", ["loans"]):
            return 201, loans.lend(db, body["member_id"], body["book_id"], today)
        case ("POST", ["loans", loan_id, "renew"]):
            return 200, loans.renew(db, int(loan_id))
        case ("POST", ["loans", loan_id, "return"]):
            return 200, loans.give_back(db, int(loan_id), today)
        case ("GET", ["reports", "late"]):
            return 200, loans.late_members(db, today)
    return NOT_FOUND


def open_route(method, parts):
    if method == "GET" and parts == ["health"]:
        return 200, {"status": "ok"}
    if method == "GET" and parts == ["version"]:
        return 200, {"service": "shelf-api", "contract": CONTRACT_VERSION}
    return None


def make_handler(db_path, token):
    class Handler(BaseHTTPRequestHandler):
        def do_GET(self):
            self._serve("GET")

        def do_POST(self):
            self._serve("POST")

        def log_message(self, format, *args):
            pass

        def _serve(self, method):
            url = urlparse(self.path)
            parts = [part for part in url.path.split("/") if part]
            status, answer = open_route(method, parts) or self._api(method, parts, parse_qs(url.query))
            payload = json.dumps(answer).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)

        def _api(self, method, parts, query):
            if parts[:1] != ["api"]:
                return NOT_FOUND
            if self.headers.get(TOKEN_HEADER) != token:
                return 401, {"error": "token required"}
            length = int(self.headers.get("Content-Length") or 0)
            db = store.connect(db_path)
            try:
                body = json.loads(self.rfile.read(length)) if length else {}
                return route(db, method, parts[1:], query, body)
            except loans.Refused as refused:
                return 409, {"error": str(refused)}
            except (KeyError, ValueError):
                return 400, {"error": "bad request"}
            finally:
                db.close()

    return Handler


def main():
    token = os.environ.get("SHELF_TOKEN")
    if not token:
        raise SystemExit("SHELF_TOKEN is not set")
    db_path = os.environ.get("SHELF_DB", "data/shelf.db")
    os.makedirs(os.path.dirname(db_path) or ".", exist_ok=True)
    if not os.path.exists(db_path):
        store.reset(db_path).close()
    port = int(os.environ.get("SHELF_PORT", "8451"))
    ThreadingHTTPServer(("127.0.0.1", port), make_handler(db_path, token)).serve_forever()


if __name__ == "__main__":
    main()
